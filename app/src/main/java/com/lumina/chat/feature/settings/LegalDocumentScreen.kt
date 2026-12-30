package com.lumina.chat.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaLegalArticle
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.core.legal.LegalDocument
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/**
 * 法律文档阅读页（用户协议 / 隐私政策）：
 * 大标题随滚动收起为玻璃顶栏，正文按章节以白卡、提示框与项目符号呈现。
 */
@Composable
fun LegalDocumentScreen(
    document: LegalDocument,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    GlassPage(
        title = tr(document.title),
        subtitle = tr(document.subtitle),
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = true,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        LuminaLegalArticle(
            article = document.article,
            listState = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
        )
    }
}
