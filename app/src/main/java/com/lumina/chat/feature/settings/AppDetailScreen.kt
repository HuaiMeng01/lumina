package com.lumina.chat.feature.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.chat.BuildConfig
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaHeroDetailPage
import com.lumina.chat.core.designsystem.component.LuminaHeroWordmark
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.update.UpdateState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 应用详情（HyperOS「我的设备」式二级页）：
 * 顶部极光 + 渐变品牌字，上滑时大字原地渐隐、顶栏标题与底色依次出现；
 * 下方只保留一张基础信息卡（版本 / UI 引擎 / 最低系统）与简短页脚，保持页面简洁。
 */
@Composable
fun AppDetailScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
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
    val heroHeight = 360.dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val heroHeightPx = with(density) { heroHeight.toPx() }
    val collapseDistancePx = with(density) { 40.dp.toPx() }
    val scrimStartPx = with(density) { 96.dp.toPx() }
    val scrimEndPx = with(density) { 168.dp.toPx() }
    val wordmarkFadePx = with(density) { 110.dp.toPx() }

    val scrollOffset = remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                heroHeightPx * 2f
            }
        }
    }
    val topBarProgress by remember {
        derivedStateOf { (scrollOffset.value / collapseDistancePx).coerceIn(0f, 1f) }
    }
    val topBarScrim by remember {
        derivedStateOf {
            ((scrollOffset.value - scrimStartPx) / (scrimEndPx - scrimStartPx)).coerceIn(0f, 1f)
        }
    }
    val heroWordmarkAlpha by remember {
        derivedStateOf {
            val p = (scrollOffset.value / wordmarkFadePx).coerceIn(0f, 1f)
            (1f - p) * (1f - p)
        }
    }
    val heroAlpha by remember {
        derivedStateOf { (1f - scrollOffset.value / (heroHeightPx * 0.55f)).coerceIn(0f, 1f) }
    }

    val version = SettingsCatalog.item(SettingsCatalog.ID_APP_VERSION).summary
    val engine = SettingsCatalog.item(SettingsCatalog.ID_APP_UI_ENGINE).summary
    val minSystem = SettingsCatalog.item(SettingsCatalog.ID_APP_MIN_SYSTEM).summary
    val buildType = if (BuildConfig.DEBUG) "Debug" else "Release"
    val updateState by AppGraph.updateManager.state.collectAsState()
    val updateSupported = !BuildConfig.DEBUG
    val updateBusy = updateState is UpdateState.Checking || updateState is UpdateState.Downloading
    val updateRowValue = when (val state = updateState) {
        UpdateState.Idle -> "检查"
        UpdateState.Checking -> "检查中"
        is UpdateState.Available -> "有新版本"
        is UpdateState.Downloading -> if (state.progress >= 0f) {
            "${(state.progress * 100).toInt()}%"
        } else {
            "下载中"
        }
        is UpdateState.Ready -> "待安装"
        UpdateState.UpToDate -> "已是最新"
        is UpdateState.Failed -> "重试"
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LuminaHeroDetailPage(
        title = SettingsPage.AppDetail.title,
        backdrop = backdrop,
        topBarProgress = topBarProgress,
        topBarScrim = topBarScrim,
        heroAlpha = heroAlpha,
        onBack = onBack,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(heroHeight)
                .padding(top = 150.dp)
                .graphicsLayer { alpha = heroWordmarkAlpha },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LuminaHeroWordmark(text = "Lumina")
                Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                Text(
                    text = version,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceVariantSummary,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = navBottom + 64.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero") {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                )
            }

            item(key = "basic") {
                LuminaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LuminaTokens.Spacing.page),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = "版本",
                        value = "$version · $buildType",
                        showChevron = false,
                    )
                    if (updateSupported) {
                        LuminaListRow(
                            title = "检查更新",
                            value = updateRowValue,
                            showChevron = !updateBusy,
                            onClick = if (updateBusy) {
                                null
                            } else {
                                { AppGraph.updateManager.onManualCheckClicked() }
                            },
                        )
                    }
                    LuminaListRow(
                        title = "UI 引擎",
                        value = engine,
                        showChevron = false,
                    )
                    LuminaListRow(
                        title = "最低系统",
                        value = minSystem,
                        showChevron = false,
                    )
                    LuminaListRow(
                        title = "开源许可",
                        value = "查看",
                        showChevron = true,
                        onClick = { showLicenses = true },
                    )
                }
            }

            item(key = "footer") {
                Text(
                    text = "Made with Miuix",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = LuminaTokens.Spacing.sm),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}