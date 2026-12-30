package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.core.legal.LegalArticle
import com.lumina.chat.core.legal.LegalBlock
import com.lumina.chat.core.legal.LegalSection
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 法律文档文章流：大标题（可选）、日期 / 许可说明、分节白卡与页脚入口。
 * 用于隐私政策、用户协议、开源协议以及新手引导内的协议查看页。
 */
@Composable
fun LuminaLegalArticle(
    article: LegalArticle,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    showHeader: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showHeader) {
            item(key = "article_header") {
                ArticleHeader(article)
            }
        } else if (article.metaLines.isNotEmpty()) {
            item(key = "meta") {
                MetaLines(article.metaLines)
            }
        }
        itemsIndexed(
            items = article.sections,
            key = { index, _ -> "section_$index" },
        ) { _, section ->
            LegalSectionCard(section)
        }
        if (footer != null) {
            item(key = "footer") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    footer()
                }
            }
        }
    }
}

/** 浅色主色提示框，用于「特别说明」与协议差异说明等高亮段落。 */
@Composable
fun LuminaCalloutBox(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
            .background(colors.primary.copy(alpha = 0.10f))
            .padding(horizontal = LuminaTokens.Spacing.lg, vertical = LuminaTokens.Spacing.md),
    ) {
        Text(
            text = tr(text),
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ArticleHeader(article: LegalArticle) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = tr(article.title),
            style = MiuixTheme.textStyles.title1,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
        Text(
            text = tr(article.subtitle),
            style = MiuixTheme.textStyles.title3,
            color = colors.onSurface,
        )
        if (article.metaLines.isNotEmpty()) {
            Spacer(Modifier.height(LuminaTokens.Spacing.sm))
            MetaLines(article.metaLines)
        }
    }
}

@Composable
private fun MetaLines(lines: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        lines.forEach { line ->
            Text(
                text = tr(line),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LegalSectionCard(section: LegalSection) {
    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(
            horizontal = LuminaTokens.Spacing.xl,
            vertical = LuminaTokens.Spacing.xl,
        ),
    ) {
        Text(
            text = tr(section.title),
            style = MiuixTheme.textStyles.title3,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        section.blocks.forEachIndexed { index, block ->
            LegalBlockView(block)
            if (index < section.blocks.lastIndex) {
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun LegalBlockView(block: LegalBlock) {
    val colors = MiuixTheme.colorScheme
    when (block) {
        is LegalBlock.Paragraph -> Text(
            text = tr(block.text),
            style = MiuixTheme.textStyles.body1,
            color = colors.onSurfaceVariantSummary,
        )

        is LegalBlock.Callout -> LuminaCalloutBox(text = block.text)

        is LegalBlock.Subheading -> Text(
            text = tr(block.text),
            style = MiuixTheme.textStyles.title4,
            color = colors.onSurface,
            modifier = Modifier.padding(top = 2.dp),
        )

        is LegalBlock.Bullets -> Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            block.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tr(item),
                        style = MiuixTheme.textStyles.body1,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
