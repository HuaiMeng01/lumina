package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.token.LuminaTokens
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 轻量 Markdown 渲染（AI 回复气泡内使用）：
 * 段落、标题、无序 / 有序列表、引用、围栏代码块（带语言标签与复制）、行内粗体 / 行内代码。
 * 不引入第三方解析库，颜色全部取 MiuixTheme。
 */
@Composable
fun LuminaMarkdown(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MiuixTheme.colorScheme.onSurface,
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val colors = MiuixTheme.colorScheme
    val inlineCodeBg = colors.surfaceContainerHigh
    val linkColor = colors.primary
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, inlineCodeBg, linkColor),
                        style = MiuixTheme.textStyles.body1,
                        color = textColor,
                    )
                }

                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MiuixTheme.textStyles.title3
                        2 -> MiuixTheme.textStyles.title4
                        else -> MiuixTheme.textStyles.body1
                    }
                    Text(
                        text = buildInlineMarkdown(block.text, inlineCodeBg, linkColor),
                        style = style,
                        color = textColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                is MdBlock.ListItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
                    ) {
                        Text(
                            text = block.marker,
                            style = MiuixTheme.textStyles.body1,
                            color = textColor,
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, inlineCodeBg, linkColor),
                            style = MiuixTheme.textStyles.body1,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MdBlock.Quote -> {
                    Text(
                        text = buildInlineMarkdown("｜ ${block.text}", inlineCodeBg, linkColor),
                        style = MiuixTheme.textStyles.body1,
                        color = colors.onSurfaceVariantSummary,
                    )
                }

                is MdBlock.Code -> {
                    MarkdownCodeBlock(language = block.language, code = block.code)
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeBlock(language: String, code: String) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics.current
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
            .background(colors.surfaceContainerHigh)
            .padding(start = LuminaTokens.Spacing.sm, end = LuminaTokens.Spacing.xs, top = LuminaTokens.Spacing.xs, bottom = LuminaTokens.Spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language.ifBlank { "code" },
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = if (copied) tr("已复制") else tr("复制"),
                onClick = {
                    haptics.click()
                    copyText(context, code)
                    copied = true
                },
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    disabledColor = Color.Transparent,
                    textColor = colors.primary,
                    disabledTextColor = colors.onSurfaceVariantSummary,
                ),
            )
        }
        Spacer(Modifier.width(LuminaTokens.Spacing.xs))
        Text(
            text = code,
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurface,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(end = LuminaTokens.Spacing.sm),
        )
    }
}

fun copyText(context: Context, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    manager.setPrimaryClip(ClipData.newPlainText("Lumina", text))
}

// ---------------- Markdown 解析（纯函数，可单测） ----------------

sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class ListItem(val marker: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
}

private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.*)$""")
private val BULLET_REGEX = Regex("""^[-*+]\s+(.*)$""")
private val NUMBERED_REGEX = Regex("""^(\d+)[.)]\s+(.*)$""")
private val QUOTE_REGEX = Regex("""^>\s?(.*)$""")

fun parseMarkdownBlocks(source: String): List<MdBlock> {
    val lines = source.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()

    fun flushParagraph() {
        if (paragraph.isNotBlank()) {
            blocks.add(MdBlock.Paragraph(paragraph.toString().trim()))
        }
        paragraph.setLength(0)
    }

    var inCode = false
    var fenceChar = '`'
    var language = ""
    val code = StringBuilder()

    for (line in lines) {
        val trimmedStart = line.trimStart()
        if (inCode) {
            if (trimmedStart.startsWith(fenceChar.toString().repeat(3))) {
                blocks.add(MdBlock.Code(language, code.toString().trimEnd('\n')))
                inCode = false
                code.setLength(0)
                language = ""
            } else {
                code.append(line).append('\n')
            }
            continue
        }
        if (trimmedStart.startsWith("```") || trimmedStart.startsWith("~~~")) {
            flushParagraph()
            fenceChar = trimmedStart[0]
            language = trimmedStart.drop(3).trim().take(24)
            inCode = true
            continue
        }
        if (line.isBlank()) {
            flushParagraph()
            continue
        }
        val heading = HEADING_REGEX.find(trimmedStart)
        if (heading != null) {
            flushParagraph()
            blocks.add(MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim()))
            continue
        }
        val bullet = BULLET_REGEX.find(trimmedStart)
        if (bullet != null) {
            flushParagraph()
            blocks.add(MdBlock.ListItem("•", bullet.groupValues[1].trim()))
            continue
        }
        val numbered = NUMBERED_REGEX.find(trimmedStart)
        if (numbered != null) {
            flushParagraph()
            blocks.add(MdBlock.ListItem("${numbered.groupValues[1]}.", numbered.groupValues[2].trim()))
            continue
        }
        val quote = QUOTE_REGEX.find(trimmedStart)
        if (quote != null) {
            flushParagraph()
            blocks.add(MdBlock.Quote(quote.groupValues[1].trim()))
            continue
        }
        if (paragraph.isNotEmpty()) paragraph.append('\n')
        paragraph.append(line.trimEnd())
    }
    if (inCode) {
        blocks.add(MdBlock.Code(language, code.toString().trimEnd('\n')))
    }
    flushParagraph()
    return blocks
}

fun buildInlineMarkdown(text: String, inlineCodeBackground: Color, linkColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val length = text.length
        while (i < length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                    continue
                }
            }
            if (text.startsWith("~~", i)) {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = inlineCodeBackground,
                        ),
                    )
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                    continue
                }
            }
            if (text[i] == '[') {
                val labelEnd = text.indexOf("](", i + 1)
                if (labelEnd > i + 1) {
                    val urlEnd = text.indexOf(')', labelEnd + 2)
                    if (urlEnd > labelEnd + 2) {
                        pushStyle(SpanStyle(color = linkColor))
                        append(text.substring(i + 1, labelEnd))
                        pop()
                        i = urlEnd + 1
                        continue
                    }
                }
            }
            append(text[i])
            i++
        }
    }
}