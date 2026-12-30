package com.lumina.chat.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaOnboardingScaffold
import com.lumina.chat.core.designsystem.component.LuminaOnboardingWelcomeHero
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.AppThemeState
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.AppLanguage
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.core.legal.LegalDocument
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class OnboardingPage(val order: Int) {
    Welcome(0),
    Language(1),
    Agreement(2),
    Preferences(3),
    Done(4),
}

private data class OnboardingView(
    val page: OnboardingPage,
    val legalDoc: LegalDocument?,
) {
    val key: String get() = legalDoc?.name ?: page.name
    val order: Float get() = if (legalDoc != null) page.order + 0.5f else page.order.toFloat()
}

/**
 * 首次启动新手引导：欢迎 → 语言 → 协议与声明 → 基础设置 → 完成。
 * 背景与玻璃按钮由 [LuminaOnboardingScaffold] 提供；本文件只负责页面内容与步骤状态。
 */
@Composable
fun OnboardingFlow(
    themeState: AppThemeState,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalLuminaHaptics.current
    var pageName by rememberSaveable { mutableStateOf(OnboardingPage.Welcome.name) }
    var legalDocName by rememberSaveable { mutableStateOf<String?>(null) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var languageName by rememberSaveable {
        mutableStateOf(AppLanguage.current(context).name)
    }

    val page = OnboardingPage.entries.firstOrNull { it.name == pageName } ?: OnboardingPage.Welcome
    val legalDoc = legalDocName?.let { name -> LegalDocument.entries.firstOrNull { it.name == name } }
    val selectedLanguage = AppLanguage.entries.firstOrNull { it.name == languageName } ?: AppLanguage.System
    val view = OnboardingView(page = page, legalDoc = legalDoc)

    // 欢迎页启动过渡：初始为略带暗幕的淡入状态，随后标题变亮、背景淡出
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        intro.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        )
    }

    val goBack: () -> Unit = {
        when {
            legalDoc != null -> legalDocName = null
            page == OnboardingPage.Language -> pageName = OnboardingPage.Welcome.name
            page == OnboardingPage.Agreement -> pageName = OnboardingPage.Language.name
            page == OnboardingPage.Preferences -> pageName = OnboardingPage.Agreement.name
            page == OnboardingPage.Done -> pageName = OnboardingPage.Preferences.name
            else -> Unit
        }
    }
    BackHandler(enabled = legalDoc != null || page != OnboardingPage.Welcome) {
        haptics.click()
        goBack()
    }

    val isWelcome = legalDoc == null && page == OnboardingPage.Welcome
    val showBack = legalDoc != null || (page != OnboardingPage.Welcome && page != OnboardingPage.Done)
    val primaryText = when {
        legalDoc != null -> null
        page == OnboardingPage.Language -> tr("继续")
        page == OnboardingPage.Agreement -> tr("继续")
        page == OnboardingPage.Preferences -> tr("继续")
        page == OnboardingPage.Done -> tr("开始使用")
        else -> null
    }
    val primaryEnabled = page != OnboardingPage.Agreement || agreed
    val arrowAlpha = if (isWelcome) ((intro.value - 0.55f) / 0.45f).coerceIn(0f, 1f) else 0f

    LuminaOnboardingScaffold(
        showBack = showBack,
        onBack = goBack,
        primaryText = primaryText,
        primaryEnabled = primaryEnabled,
        onPrimaryClick = {
            when (page) {
                OnboardingPage.Language -> pageName = OnboardingPage.Agreement.name
                OnboardingPage.Agreement -> if (agreed) pageName = OnboardingPage.Preferences.name
                OnboardingPage.Preferences -> pageName = OnboardingPage.Done.name
                OnboardingPage.Done -> onFinished()
                OnboardingPage.Welcome -> Unit
            }
        },
        showArrow = isWelcome,
        arrowEnabled = intro.value > 0.8f,
        arrowAlpha = arrowAlpha,
        onArrowClick = { pageName = OnboardingPage.Language.name },
        dimOverlay = if (isWelcome) (1f - intro.value) * 0.62f else 0f,
    ) {
        AnimatedContent(
            targetState = view,
            contentKey = { it.key },
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val forward = targetState.order >= initialState.order
                val enter = if (forward) {
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = LuminaTokens.Motion.Slow, easing = FastOutSlowInEasing),
                        initialOffsetX = { width -> width / 4 },
                    ) + fadeIn(tween(durationMillis = LuminaTokens.Motion.Medium))
                } else {
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = LuminaTokens.Motion.Slow, easing = FastOutSlowInEasing),
                        initialOffsetX = { width -> -width / 5 },
                    ) + fadeIn(tween(durationMillis = LuminaTokens.Motion.Medium))
                }
                val exit = if (forward) {
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = LuminaTokens.Motion.Medium, easing = FastOutSlowInEasing),
                        targetOffsetX = { width -> -width / 7 },
                    ) + fadeOut(tween(durationMillis = LuminaTokens.Motion.Fast))
                } else {
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = LuminaTokens.Motion.Medium, easing = FastOutSlowInEasing),
                        targetOffsetX = { width -> width / 4 },
                    ) + fadeOut(tween(durationMillis = LuminaTokens.Motion.Fast))
                }
                enter.togetherWith(exit)
            },
            label = "onboarding-page",
        ) { target ->
            if (target.legalDoc != null) {
                LegalViewerScreen(
                    document = target.legalDoc,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                when (target.page) {
                    OnboardingPage.Welcome -> WelcomeScreen(
                        alpha = intro.value,
                        modifier = Modifier.fillMaxSize(),
                    )

                    OnboardingPage.Language -> LanguageScreen(
                        selectedLanguage = selectedLanguage,
                        onSelect = { language ->
                            haptics.click()
                            languageName = language.name
                            AppLanguage.apply(context, language)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    OnboardingPage.Agreement -> AgreementScreen(
                        agreed = agreed,
                        onAgreedChange = { agreed = it },
                        onOpenLegal = { doc -> legalDocName = doc.name },
                        modifier = Modifier.fillMaxSize(),
                    )

                    OnboardingPage.Preferences -> PreferencesScreen(
                        themeState = themeState,
                        modifier = Modifier.fillMaxSize(),
                    )

                    OnboardingPage.Done -> DoneScreen(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = LuminaTokens.Spacing.xxl),
        contentAlignment = Alignment.Center,
    ) {
        LuminaOnboardingWelcomeHero(
            title = "Lumina",
            subtitle = tr("本地优先的 AI 对话伙伴"),
            alpha = alpha,
        )
    }
}

@Composable
private fun LanguageScreen(
    selectedLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LuminaTokens.Spacing.xl)
            .padding(top = 72.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = MiuixIcons.Translate,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
        Text(
            text = tr("设置语言"),
            style = MiuixTheme.textStyles.title2,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.xxl))

        AppLanguage.entries.forEach { language ->
            val selected = language == selectedLanguage
            val label = if (language == AppLanguage.System) tr(language.labelZh) else language.labelZh
            LuminaCard(
                onClick = { onSelect(language) },
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.xl, vertical = 0.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md),
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.title3,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = MiuixIcons.Ok,
                            contentDescription = tr("已选"),
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.md))
        }
    }
}

@Composable
private fun AgreementScreen(
    agreed: Boolean,
    onAgreedChange: (Boolean) -> Unit,
    onOpenLegal: (LegalDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 104.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LuminaTokens.Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(64.dp))
            Icon(
                imageVector = MiuixIcons.Notes,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Text(
                text = tr("协议与声明"),
                style = MiuixTheme.textStyles.title2,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(LuminaTokens.Spacing.md))
            Text(
                text = tr("你需要同意《Lumina 用户协议》和《Lumina 隐私政策》才可继续使用 Lumina。我们会严格遵守相关法律法规并保护你的个人信息。"),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.sm),
            )
            Spacer(Modifier.height(26.dp))
            LuminaCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.xl, vertical = 4.dp),
            ) {
                LuminaListRow(
                    title = tr("《Lumina 用户协议》"),
                    showChevron = true,
                    onClick = { onOpenLegal(LegalDocument.Terms) },
                )
                HorizontalDivider(color = colors.onSurfaceVariantSummary.copy(alpha = 0.14f))
                LuminaListRow(
                    title = tr("《Lumina 隐私政策》"),
                    showChevron = true,
                    onClick = { onOpenLegal(LegalDocument.Privacy) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LuminaTokens.Spacing.xxl)
                .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                .toggleable(
                    value = agreed,
                    role = Role.Checkbox,
                    onValueChange = { checked ->
                        haptics.toggle()
                        onAgreedChange(checked)
                    },
                )
                .padding(vertical = LuminaTokens.Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (agreed) colors.primary else colors.surfaceContainer)
                    .border(
                        width = 1.5.dp,
                        color = if (agreed) colors.primary else colors.onSurfaceVariantSummary.copy(alpha = 0.55f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (agreed) {
                    Icon(
                        imageVector = MiuixIcons.Ok,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.width(LuminaTokens.Spacing.sm))
            Text(
                text = tr("我已阅读并同意《Lumina 用户协议》和《Lumina 隐私政策》"),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PreferencesScreen(
    themeState: AppThemeState,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LuminaTokens.Spacing.xl)
            .padding(top = 64.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = MiuixIcons.Settings,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(60.dp),
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
        Text(
            text = tr("基础设置"),
            style = MiuixTheme.textStyles.title2,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.md))
        Text(
            text = tr("以下选项会作为应用的初始偏好，之后随时可以在设置里修改。"),
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.sm),
        )
        Spacer(Modifier.height(26.dp))

        LuminaCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
        ) {
            LuminaSwitchRow(
                title = tr("自动切换深色模式"),
                summary = tr("跟随系统深浅色自动切换"),
                checked = themeState.autoDarkMode,
                onCheckedChange = { themeState.autoDarkMode = it },
            )
        }
        Spacer(Modifier.height(LuminaTokens.Spacing.md))
        LuminaCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
        ) {
            LuminaSwitchRow(
                title = tr("高级材质"),
                summary = tr("为界面启用模糊与玻璃效果"),
                checked = themeState.advancedMaterial,
                onCheckedChange = { themeState.advancedMaterial = it },
            )
            HorizontalDivider(color = colors.onSurfaceVariantSummary.copy(alpha = 0.14f))
            LuminaSwitchRow(
                title = tr("预测性返回"),
                summary = tr("返回手势预览上一页"),
                checked = themeState.predictiveBack,
                onCheckedChange = { themeState.predictiveBack = it },
            )
            HorizontalDivider(color = colors.onSurfaceVariantSummary.copy(alpha = 0.14f))
            LuminaSwitchRow(
                title = tr("触感反馈"),
                summary = tr("点击与切换时轻微振动"),
                checked = themeState.hapticFeedback,
                onCheckedChange = { themeState.hapticFeedback = it },
            )
        }
    }
}

@Composable
private fun DoneScreen(modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 104.dp)
            .padding(horizontal = LuminaTokens.Spacing.xxl),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Lumina",
                style = MiuixTheme.textStyles.title1,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = tr("设置已完成，开始和 AI 对话吧。"),
                style = MiuixTheme.textStyles.body1,
                color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LegalViewerScreen(
    document: LegalDocument,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LuminaTokens.Spacing.xl)
            .padding(top = 76.dp, bottom = LuminaTokens.Spacing.xxl),
    ) {
        Text(
            text = tr(document.title),
            style = MiuixTheme.textStyles.title2,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr(document.updatedAt),
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.lg))

        document.sections.forEach { section ->
            Text(
                text = tr(section.title),
                style = MiuixTheme.textStyles.title4,
                color = colors.onSurface,
                modifier = Modifier.padding(start = 4.dp, top = LuminaTokens.Spacing.xs, bottom = LuminaTokens.Spacing.sm),
            )
            LuminaCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(
                    horizontal = LuminaTokens.Spacing.card,
                    vertical = LuminaTokens.Spacing.md,
                ),
            ) {
                Text(
                    text = tr(section.body),
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurface,
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.md))
        }
    }
}