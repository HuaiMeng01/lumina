package com.lumina.chat.feature.update

import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lumina.chat.BuildConfig
import com.lumina.chat.R
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingButton
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.util.VersionCompare
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.update.AppUpdateInfo
import com.lumina.chat.data.update.UpdateState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * 更新页：版本概览卡 + 历史版本列表 + 底部玻璃「检查更新」按钮。
 * 点击顶部版本卡以竖向翻面动画进入当前版本（已是最新 / 待更新）的更新日志；
 * 点击历史版本卡进入全部更新日志并定位到对应版本。
 */
@Composable
fun UpdateScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val manager = AppGraph.updateManager
    val state by manager.state.collectAsState()
    val releases by manager.releases.collectAsState()
    val loading by manager.releasesLoading.collectAsState()
    val homeListState = rememberLazyListState()
    val logListState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val localDensity = LocalDensity.current
    val haptics = LocalLuminaHaptics.current

    var showChangelog by rememberSaveable { mutableStateOf(false) }
    var showAllLogs by rememberSaveable { mutableStateOf(false) }
    var logVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val rotation = remember { Animatable(0f) }
    var flipping by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val flipTo: (() -> Unit) -> Unit = { changeContent ->
        if (!flipping) {
            flipping = true
            haptics.click()
            scope.launch {
                rotation.animateTo(
                    targetValue = 88f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                )
                changeContent()
                rotation.snapTo(-88f)
                rotation.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
                flipping = false
            }
        }
    }

    LaunchedEffect(Unit) {
        manager.refreshReleases()
    }

    BackHandler(enabled = showChangelog) {
        flipTo {
            showChangelog = false
            showAllLogs = false
        }
    }

    val busy = state is UpdateState.Checking || state is UpdateState.Downloading
    val downloadProgress = (state as? UpdateState.Downloading)?.progress?.coerceIn(0f, 1f)
    val buttonText = when (val current = state) {
        UpdateState.Checking -> tr("正在检查")
        is UpdateState.Downloading -> if (current.progress >= 0f) {
            tr("下载中 %1\$d%%", (current.progress.coerceIn(0f, 1f) * 100).toInt())
        } else {
            tr("下载中")
        }
        is UpdateState.Ready -> tr("安装更新")
        else -> tr("检查更新")
    }
    val activeListState = if (showChangelog) logListState else homeListState
    val activeRelease = when (val current = state) {
        is UpdateState.Available -> current.info
        is UpdateState.Downloading -> current.info
        is UpdateState.Ready -> current.info
        else -> releases.firstOrNull()
    }
    val historyReleases = remember(releases, activeRelease?.versionName) {
        releases.filter { it.versionName != activeRelease?.versionName }
    }
    val singleRelease = logVersion?.let { version ->
        releases.firstOrNull { it.versionName == version }
    } ?: activeRelease

    GlassPage(
        title = when {
            !showChangelog -> tr("更新")
            showAllLogs -> tr("全部更新日志")
            else -> tr("更新日志")
        },
        subtitle = "",
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = activeListState.canScrollBackward,
        reserveBottomNav = false,
        onBack = {
            if (showChangelog) {
                flipTo {
                    showChangelog = false
                    showAllLogs = false
                }
            } else {
                onBack()
            }
        },
        bottomBar = if (showChangelog) {
            null
        } else {
            {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    LuminaGlassFloatingButton(
                        text = buttonText,
                        onClick = manager::onManualCheckClicked,
                        backdrop = backdrop,
                        enabled = !busy,
                        progress = downloadProgress,
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = rotation.value
                    cameraDistance = 16f * localDensity.density
                    transformOrigin = TransformOrigin.Center
                    alpha = (1f - abs(rotation.value) / 140f).coerceIn(0.55f, 1f)
                },
        ) {
            if (showChangelog) {
                UpdateLogContent(
                    padding = padding,
                    listState = logListState,
                    releases = if (showAllLogs) releases else listOfNotNull(singleRelease),
                    loading = loading,
                    scrollBehavior = scrollBehavior,
                    targetVersion = if (showAllLogs) logVersion else null,
                )
            } else {
                UpdateHomeContent(
                    padding = padding,
                    listState = homeListState,
                    state = state,
                    activeRelease = activeRelease,
                    historyReleases = historyReleases,
                    loading = loading,
                    scrollBehavior = scrollBehavior,
                    onOpenFeaturedLog = {
                        flipTo {
                            logVersion = activeRelease?.versionName
                            showAllLogs = false
                            showChangelog = true
                        }
                    },
                    onOpenHistoryLog = { release ->
                        flipTo {
                            logVersion = release.versionName
                            showAllLogs = true
                            showChangelog = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun UpdateHomeContent(
    padding: PaddingValues,
    listState: LazyListState,
    state: UpdateState,
    activeRelease: AppUpdateInfo?,
    historyReleases: List<AppUpdateInfo>,
    loading: Boolean,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior,
    onOpenFeaturedLog: () -> Unit,
    onOpenHistoryLog: (AppUpdateInfo) -> Unit,
) {
    // 返回更新页时恢复顶栏折叠状态，不重置列表滚动位置
    LaunchedEffect(Unit) {
        withFrameNanos { }
        scrollBehavior.state.heightOffset = if (listState.canScrollBackward) {
            scrollBehavior.state.heightOffsetLimit
        } else {
            0f
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = LuminaTokens.Spacing.page,
            end = LuminaTokens.Spacing.page,
            top = padding.calculateTopPadding() + LuminaTokens.Spacing.xs,
            bottom = padding.calculateBottomPadding() +
                LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            UpdateHeroCard(
                state = state,
                release = activeRelease,
                loading = loading,
                onClick = onOpenFeaturedLog,
            )
        }
        if (historyReleases.isEmpty()) {
            if (activeRelease == null) {
                item(key = "empty") {
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
                    ) {
                        Text(
                            text = if (loading) tr("正在获取更新日志…") else tr("暂无更新日志"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        } else {
            item(key = "history_header") {
                Text(
                    text = tr("历史版本"),
                    style = MiuixTheme.textStyles.title4,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = LuminaTokens.Spacing.sm),
                )
            }
            items(historyReleases, key = { "history-${it.versionName}" }) { release ->
                ReleaseCard(
                    release = release,
                    onClick = { onOpenHistoryLog(release) },
                )
            }
        }
    }
}

@Composable
private fun UpdateLogContent(
    padding: PaddingValues,
    listState: LazyListState,
    releases: List<AppUpdateInfo>,
    loading: Boolean,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior,
    targetVersion: String? = null,
) {
    // 每次进入日志页只定位一次；后台刷新版本列表时不再把用户拉回目标版本
    var positioned by remember(targetVersion) { mutableStateOf(false) }
    LaunchedEffect(releases, targetVersion) {
        if (positioned || releases.isEmpty()) return@LaunchedEffect
        val resolved = targetVersion?.let { version ->
            releases.indexOfFirst { it.versionName == version }
        }
        val index = if (resolved != null && resolved >= 0) resolved else 0
        if (index in releases.indices) {
            listState.scrollToItem(index)
            // 程序化滚动不经过 nestedScroll，顶栏不会自动收起；这里同步顶栏折叠状态
            withFrameNanos { }
            scrollBehavior.state.heightOffset = if (index > 0) {
                scrollBehavior.state.heightOffsetLimit
            } else {
                0f
            }
            positioned = true
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = LuminaTokens.Spacing.page,
            end = LuminaTokens.Spacing.page,
            top = padding.calculateTopPadding() + LuminaTokens.Spacing.xs,
            bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (releases.isEmpty()) {
            item(key = "empty") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
                ) {
                    Text(
                        text = if (loading) tr("正在获取更新日志…") else tr("暂无更新日志"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(releases, key = { it.versionName }) { release ->
                ReleaseCard(release = release)
            }
        }
    }
}

@Composable
private fun UpdateHeroCard(
    state: UpdateState,
    release: AppUpdateInfo?,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val primary = colors.primary
    val displayVersion = release?.versionName ?: BuildConfig.VERSION_NAME.removeSuffix("-debug")
    val currentVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug")
    val date = release?.let { formatReleaseDate(it.publishedAt) }.orEmpty()
    val count = release?.let { changelogCount(it.changelog) } ?: 0
    val meta = buildList {
        if (date.isNotBlank()) add(date)
        if (count > 0) add(tr("共 %1\$d 项", count))
    }.joinToString(" · ")
    val highlighted = state is UpdateState.Available ||
        state is UpdateState.Downloading ||
        state is UpdateState.Ready

    LuminaCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LuminaTokens.Radius.sheet,
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.20f),
                            colors.surfaceContainer,
                            primary.copy(alpha = 0.07f),
                        ),
                    ),
                ),
        ) {
            val gridColor = primary.copy(alpha = 0.07f)
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 26.dp.toPx()
                val stroke = 1.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), stroke)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), stroke)
                    y += step
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(LuminaTokens.Spacing.xl),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp)),
                    )
                    Spacer(Modifier.width(LuminaTokens.Spacing.md))
                    Column {
                        Text(
                            text = "Lumina",
                            style = MiuixTheme.textStyles.title3,
                            color = colors.onSurface,
                        )
                        Text(
                            text = "v$currentVersion",
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                Row {
                    Text(
                        text = "v",
                        style = MiuixTheme.textStyles.title4,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = displayVersion,
                        style = MiuixTheme.textStyles.headline1,
                        color = colors.onSurface,
                        modifier = Modifier.alignByBaseline(),
                    )
                }

                Spacer(Modifier.height(LuminaTokens.Spacing.sm))

                val metaText = when {
                    meta.isNotBlank() -> meta
                    loading -> tr("正在获取版本信息…")
                    else -> tr("检查更新以获取版本信息")
                }
                Text(
                    text = metaText,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                )

                Spacer(Modifier.height(LuminaTokens.Spacing.xxl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = statusLabel(state, loading),
                        highlighted = highlighted,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tr("更新日志"),
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = MiuixIcons.ChevronForward,
                            contentDescription = null,
                            tint = colors.onSurfaceVariantSummary,
                            modifier = Modifier.size(LuminaTokens.Size.Chevron),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    highlighted: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (highlighted) colors.primary else colors.surfaceContainer)
            .border(
                width = 1.dp,
                color = if (highlighted) colors.primary else colors.primary.copy(alpha = 0.18f),
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (highlighted) colors.onPrimary else colors.primary),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = if (highlighted) colors.onPrimary else colors.onSurface,
        )
    }
}

@Composable
private fun ReleaseCard(
    release: AppUpdateInfo,
    onClick: (() -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val date = formatReleaseDate(release.publishedAt)
    val lines = remember(release.changelog) { parseChangelog(release.changelog) }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "v${release.versionName}",
                style = MiuixTheme.textStyles.title3,
                color = colors.onSurface,
            )
            val isBeta = VersionCompare.isBetaVersion(release.versionName)
            Spacer(Modifier.width(LuminaTokens.Spacing.sm))
            Text(
                text = if (isBeta) tr("测试版") else tr("正式版"),
                style = MiuixTheme.textStyles.body2,
                color = if (isBeta) colors.primary else colors.onSurfaceVariantSummary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isBeta) {
                            colors.primary.copy(alpha = 0.12f)
                        } else {
                            colors.onSurfaceVariantSummary.copy(alpha = 0.10f)
                        },
                    )
                    .padding(horizontal = LuminaTokens.Spacing.sm, vertical = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            if (date.isNotBlank()) {
                Text(
                    text = date,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.height(LuminaTokens.Spacing.md))
        if (lines.isEmpty()) {
            Text(
                text = tr("暂无更新说明"),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        } else {
            lines.forEachIndexed { index, line ->
                if (index > 0) Spacer(Modifier.height(10.dp))
                if (line.bullet) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.onSurfaceVariantSummary.copy(alpha = 0.7f)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = line.text,
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Text(
                        text = line.text,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }

    if (onClick != null) {
        LuminaCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
        ) {
            content()
        }
    } else {
        LuminaCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
        ) {
            content()
        }
    }
}

@Composable
private fun statusLabel(state: UpdateState, loading: Boolean): String = when (state) {
    UpdateState.Idle -> when {
        loading -> tr("正在获取")
        BuildConfig.DEBUG -> tr("开发版本")
        else -> tr("已是最新")
    }
    UpdateState.Checking -> tr("正在检查")
    is UpdateState.Available -> if (VersionCompare.isBetaVersion(state.info.versionName)) {
        tr("发现测试版")
    } else {
        tr("发现新版本")
    }
    is UpdateState.Downloading -> if (VersionCompare.isBetaVersion(state.info.versionName)) {
        tr("发现测试版")
    } else {
        tr("发现新版本")
    }
    is UpdateState.Ready -> tr("更新已下载")
    UpdateState.UpToDate -> if (BuildConfig.DEBUG) tr("开发版本") else tr("已是最新")
    is UpdateState.Failed -> tr("检查失败")
}

private data class ChangelogLine(
    val text: String,
    val bullet: Boolean,
)

private fun parseChangelog(text: String): List<ChangelogLine> {
    return text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { raw ->
            val bullet = raw.startsWith("- ") || raw.startsWith("* ") || raw.startsWith("• ")
            ChangelogLine(
                text = if (bullet) raw.drop(2).trim() else raw,
                bullet = bullet,
            )
        }
}

private fun changelogCount(text: String): Int {
    val lines = parseChangelog(text)
    val bullets = lines.count { it.bullet }
    return if (bullets > 0) bullets else lines.size
}

private fun formatReleaseDate(raw: String): String {
    val date = raw.take(10)
    return if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(date)) date else ""
}
