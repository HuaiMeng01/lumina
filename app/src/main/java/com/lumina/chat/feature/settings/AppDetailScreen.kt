package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lumina.chat.R
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaHeroDetailPage
import com.lumina.chat.core.designsystem.component.LuminaHeroWordmark
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaRepoSheet
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val LUMINA_GITHUB_URL = "https://github.com/HuaiMeng01/lumina"
private const val LUMINA_GITEE_URL = "https://gitee.com/huaimenga/lumina"

private data class AcknowledgementsItem(
    val name: String,
    val author: String,
)

private val acknowledgements = listOf(
    AcknowledgementsItem(name = "Miuix", author = "Yukonga"),
    AcknowledgementsItem(name = "Jetpack Compose", author = "Google"),
    AcknowledgementsItem(name = "OkHttp", author = "Square"),
    AcknowledgementsItem(name = "Kotlin", author = "JetBrains"),
    AcknowledgementsItem(name = "WorkManager", author = "Google"),
)

/**
 * 应用详情（动态极光 + 半透明卡片式关于页）：
 * 顶部居中展示应用图标、渐变品牌字与版本号；下方依次是仓库 / 协议 / 许可信息卡，
 * 以及可展开收起的「特别致谢」卡片。
 *
 * 滚动行为：
 * - 顶部极光背景持续变化；上滑时极光淡出为页面底色，到底部为纯白/深灰底；
 * - 顶栏使用 Miuix 原生 `GlassTopAppBar`：顶部仅显示圆形玻璃返回键，滚动后标题与渐进模糊带淡入。
 */
@Composable
fun AppDetailScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showAgreement by rememberSaveable { mutableStateOf(false) }
    var showTerms by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    if (showPrivacy) {
        BackHandler { showPrivacy = false }
        PrivacyPolicyScreen(
            backdrop = backdrop,
            onBack = { showPrivacy = false },
        )
        return
    }
    if (showTerms) {
        BackHandler { showTerms = false }
        TermsOfServiceScreen(
            backdrop = backdrop,
            onBack = { showTerms = false },
        )
        return
    }
    if (showAgreement) {
        BackHandler { showAgreement = false }
        OpenSourceAgreementScreen(
            backdrop = backdrop,
            onBack = { showAgreement = false },
        )
        return
    }
    if (showLicenses) {
        BackHandler { showLicenses = false }
        OpenSourceLicensesScreen(
            backdrop = backdrop,
            onBack = { showLicenses = false },
        )
        return
    }

    val colors = MiuixTheme.colorScheme
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val titleFadeStartPx = with(density) { 12.dp.toPx() }
    val titleFadeEndPx = with(density) { 72.dp.toPx() }
    val auroraFadeStartPx = with(density) { 8.dp.toPx() }
    val auroraFadeEndPx = with(density) { 112.dp.toPx() }

    val scrollOffset = remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                auroraFadeEndPx + 1f
            }
        }
    }
    val topBarTitleAlpha by remember {
        derivedStateOf {
            ((scrollOffset.value - titleFadeStartPx) / (titleFadeEndPx - titleFadeStartPx))
                .coerceIn(0f, 1f)
        }
    }
    val auroraAlpha by remember {
        derivedStateOf {
            val p = ((scrollOffset.value - auroraFadeStartPx) / (auroraFadeEndPx - auroraFadeStartPx))
                .coerceIn(0f, 1f)
            1f - p * p * (3f - 2f * p)
        }
    }
    val heroHeight = 200.dp
    val versionEndPx = with(density) { 40.dp.toPx() }
    val wordmarkStartPx = with(density) { 28.dp.toPx() }
    val wordmarkEndPx = with(density) { 88.dp.toPx() }
    val iconStartPx = with(density) { 68.dp.toPx() }
    val iconEndPx = with(density) { 132.dp.toPx() }
    val versionShiftPx = with(density) { 6.dp.toPx() }
    val wordmarkShiftPx = with(density) { 10.dp.toPx() }
    val iconShiftPx = with(density) { 6.dp.toPx() }

    fun heroProgress(startPx: Float, endPx: Float): Float {
        val offset = if (listState.firstVisibleItemIndex > 0) {
            iconEndPx + 1f
        } else {
            listState.firstVisibleItemScrollOffset.toFloat()
        }
        val raw = ((offset - startPx) / (endPx - startPx)).coerceIn(0f, 1f)
        return raw * raw * (3f - 2f * raw)
    }

    val version = SettingsCatalog.item(SettingsCatalog.ID_APP_VERSION).summary.removeSuffix("-debug")
    val acceptBeta by AppGraph.updateManager.acceptBeta.collectAsState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current
    var creditsExpanded by rememberSaveable { mutableStateOf(true) }
    var showRepoSheet by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (creditsExpanded) 270f else 90f,
        animationSpec = androidx.compose.animation.core.tween(LuminaTokens.Motion.Fast),
        label = "credits-chevron",
    )

    LuminaHeroDetailPage(
        title = SettingsPage.AppDetail.title,
        titleAlpha = topBarTitleAlpha,
        auroraAlpha = auroraAlpha,
        backdrop = backdrop,
        onBack = onBack,
        modifier = Modifier.fillMaxSize(),
    ) {
        // 固定的 Hero 头部：随列表滚动依次缩小淡出版本号 → Lumina → 应用图标
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusTop + 36.dp)
                .height(heroHeight)
                .zIndex(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = tr("Lumina 图标"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(76.dp)
                        .graphicsLayer {
                            val p = heroProgress(iconStartPx, iconEndPx)
                            alpha = 1f - p
                            val scale = 1f - 0.26f * p
                            scaleX = scale
                            scaleY = scale
                            translationY = -iconShiftPx * p
                        }
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(LuminaTokens.Radius.card),
                            clip = false,
                        )
                        .clip(RoundedCornerShape(LuminaTokens.Radius.card))
                        .background(colors.surface),
                )
                Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                LuminaHeroWordmark(
                    text = "Lumina",
                    modifier = Modifier.graphicsLayer {
                        val p = heroProgress(wordmarkStartPx, wordmarkEndPx)
                        alpha = 1f - p
                        val scale = 1f - 0.24f * p
                        scaleX = scale
                        scaleY = scale
                        translationY = -wordmarkShiftPx * p
                    },
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "v$version",
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                    modifier = Modifier.graphicsLayer {
                        val p = heroProgress(0f, versionEndPx)
                        alpha = 1f - p
                        val scale = 1f - 0.22f * p
                        scaleX = scale
                        scaleY = scale
                        translationY = -versionShiftPx * p
                    },
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusTop + 36.dp,
                bottom = navBottom + 160.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero") {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                )
            }

            item(key = "update-channel") {
                LuminaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuminaTokens.Spacing.page),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                    containerAlpha = LuminaTokens.Alpha.FrostedCard,
                ) {
                    LuminaSwitchRow(
                        title = tr("接受测试版"),
                        summary = tr("开启后可接收测试版更新"),
                        checked = acceptBeta,
                        onCheckedChange = { AppGraph.updateManager.setAcceptBeta(it) },
                    )
                }
            }

            item(key = "about") {
                LuminaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuminaTokens.Spacing.page),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                    containerAlpha = LuminaTokens.Alpha.FrostedCard,
                ) {
                    LuminaListRow(
                        title = tr("项目仓库"),
                        showChevron = true,
                        onClick = { showRepoSheet = true },
                    )
                    LuminaListRow(
                        title = tr("用户协议"),
                        showChevron = true,
                        onClick = { showTerms = true },
                    )
                    LuminaListRow(
                        title = tr("隐私政策"),
                        value = tr("已同意"),
                        valueColor = colors.error,
                        showChevron = true,
                        onClick = { showPrivacy = true },
                    )
                    LuminaListRow(
                        title = tr("开源协议"),
                        value = "Apache-2.0",
                        showChevron = true,
                        onClick = { showAgreement = true },
                    )
                    LuminaListRow(
                        title = tr("开源许可"),
                        value = tr("第三方组件"),
                        showChevron = true,
                        onClick = { showLicenses = true },
                    )
                }
            }

            item(key = "thanks") {
                LuminaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuminaTokens.Spacing.page),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                    containerAlpha = LuminaTokens.Alpha.FrostedCard,
                ) {
                    BasicComponent(
                        modifier = Modifier.fillMaxWidth(),
                        title = tr("特别致谢"),
                        endActions = {
                            Icon(
                                imageVector = MiuixIcons.ChevronForward,
                                contentDescription = if (creditsExpanded) tr("收起") else tr("展开"),
                                tint = colors.onSurfaceVariantActions,
                                modifier = Modifier
                                    .size(LuminaTokens.Size.Chevron)
                                    .graphicsLayer { rotationZ = chevronRotation },
                            )
                        },
                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
                        onClick = {
                            haptics.click()
                            creditsExpanded = !creditsExpanded
                        },
                    )
                    AnimatedVisibility(
                        visible = creditsExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(modifier = Modifier.padding(bottom = LuminaTokens.Spacing.xs)) {
                            acknowledgements.forEach { item ->
                                LuminaListRow(
                                    title = item.name,
                                    value = item.author,
                                    titleColor = colors.primary,
                                    showChevron = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LuminaRepoSheet(
        show = showRepoSheet,
        onDismissRequest = { showRepoSheet = false },
        backdrop = backdrop,
        onOpenGithub = {
            showRepoSheet = false
            runCatching { uriHandler.openUri(LUMINA_GITHUB_URL) }
        },
        onOpenGitee = {
            showRepoSheet = false
            runCatching { uriHandler.openUri(LUMINA_GITEE_URL) }
        },
    )
}