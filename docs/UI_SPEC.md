# Lumina UI 规范

> 版本：v1.1.5-01b　UI 引擎：Miuix 0.9.5-beta03（`miuix-ui` / `miuix-glass` / `miuix-icons`）
> 适用代码：`app/src/main/java/com/lumina/chat/core/designsystem/` 与全部 `feature/`

---

## 1. 设计原则

1. **Miuix 原生，不混血。** 所有基础控件（`Text` / `Icon` / `Card` / `Button` / `Switch` / `TabRow` / `SmallTitle` / `HorizontalDivider` / `Scaffold` / `TextField`）一律来自 `top.yukonga.miuix.kmp.basic`，**禁止** `androidx.compose.material*` 与 `material-icons`。
2. **玻璃是 chrome，不是内容。** OS4 玻璃语言只用于悬浮在内容之上的「框架层」：顶栏、底部导航、FAB、图标按钮、输入栏、对话框。内容本体（列表卡片、消息气泡）不套玻璃。
3. **先有不透明的画布，才有玻璃。** 玻璃靠采样下层像素做模糊/折射。页面必须有一块不透明采样层（`AmbientWallpaper` + 内容），否则玻璃看起来只是白卡片。
4. **颜色全部来自主题。** 业务代码只允许读 `MiuixTheme.colorScheme`，禁止硬编码色值（`Color(0x...)`）。
5. **玻璃不套玻璃。** 一块玻璃表面不能开在另一块玻璃表面之上（采样层内禁止出现任何 `.glass.` 组件）。

---

## 2. 玻璃材质与分层模型

### 2.1 页面分层（`GlassPage` 强制）

```
Box(fillMaxSize)
├── 采样层  Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
│     ├── AmbientWallpaper   ← 不透明的柔光壁纸（画布）
│     └── content(padding)   ← 列表 / 消息 / 设置项（不透明或半透明表面，绝不放玻璃）
│
├── 玻璃层  GlassTopAppBar（顶栏，大标题 + 返回 + actions）
├── 玻璃层  floatingActionButton（可选）
└── 玻璃层  bottomBar（可选，如聊天输入栏；位于采样层之外）
```

- 采样层与玻璃层必须是**兄弟节点**（不能把玻璃放进采样层 Box 里）。
- 页面内容通过 `content(PaddingValues)` 拿到避让区：`top = 状态栏 + TopBarCollapsed(64) + [TopBarLargeExtra(56) if expandable]`；`bottom = 导航栏 + NavBarHeight(54) + NavBarBottomGap(10) + NavClearance(12)`。滚动时列表滑到顶栏下方，被玻璃模糊折射——这是玻璃有生命感的来源。
- 二级页（会话页、设置子页）使用 `expandable = false` + `reserveBottomNav = false`，隐藏底部导航，此时底部只留 `导航栏 + NavClearance`；`reserveBottomNav = true`（一级页默认）时底部额外叠加 `NavBarHeight(54) + NavBarBottomGap(10)`。会话页输入栏放 `bottomBar` 插槽，调用方自行叠加 `WindowInsets.navigationBars.union(WindowInsets.ime)`，让输入栏停在键盘之上。
- `backdrop` 每页独立：一级 Tab 用 `messagesBackdrop` / `settingsBackdrop`，会话用 `chatBackdrop`，设置二级页共用 `settingsSubBackdrop`。

### 2.2 背板（Backdrop）规则

| 规则 | 说明 |
| --- | --- |
| 每页一块独立背板 | 在 `feature/home/LuminaApp.kt` 里 `rememberLayerBackdrop()` 创建 `messagesBackdrop` / `settingsBackdrop` / `chatBackdrop` 并传入页面。 |
| 为什么不能共用 | `AnimatedContent` 切换期间新旧两页同时组合，共用背板会互相覆盖采样，玻璃出现残影 / 跳色。 |
| 谁负责录制 | 只有 `GlassPage` 的采样层挂 `Modifier.layerBackdrop(backdrop)`。 |
| 谁能创建 | 只有 `feature/home`（外壳）与 `core/designsystem`。其它 feature 只把注入的 `LayerBackdrop` 透传给 designsystem 封装。 |
| 谁在采样 | 顶栏、底部导航、FAB、图标按钮、输入栏、对话框都用「**当前页**的背板」做 `backdrop`。 |

### 2.3 材质映射（全局材质配置）

所有玻璃表面的材质不在业务层散写，统一由 `LuminaTheme` 推导成 `LuminaGlassSpec` 并经 `LocalLuminaGlassSpec` 下发；`GlassPage` 系列封装与 `LuminaDialogs` 把 `style / material / stroke` 透传给每个 Miuix 玻璃组件。业务层不直接摸 `GlassMaterials` / `GlassDefaults`。

| 场景 | 高级材质 开启 | 高级材质 关闭 |
| --- | --- | --- |
| 顶栏 `GlassTopAppBar` | 传全局 `style / material / stroke` + 当前页 `backdrop`，并开启 `progressiveBlur` 让滚动后的顶栏呈现渐进模糊带与圆形玻璃按钮（柔光玻璃更通透、轻柔透砂更雾白） | `backdrop = null` → 组件纯色 fallback |
| 底部导航 `GlassNavigationBar` | 传全局 `style / material` + 当前页 `backdrop` | `backdrop = null`、`material = null` → 纯色胶囊 |
| FAB `GlassFloatingActionButton` | 全局 `style / stroke` + 由全局材质按材质风格派生主色玻璃 `material`（柔光玻璃主色层 55%，轻柔透砂 72%，保留模糊 / 折射层次） | `backdrop = null` → `fill = primary` 主色实心圆 |
| 图标按钮 `GlassIconButton` | 全局 `style / material` + 传入或继承的 `backdrop` | `backdrop = null` → 纯色按钮 |
| 输入栏 / 自定义面板 `glassPanel` | 全局 `style / material / stroke` + `GlassShadows.Regular` | 跳过 `glassPanel`，只用 `fallback` 纯色底 |
| 对话框 `GlassDialog` | 全局 `style / material / stroke` + `backdrop` | `backdrop = null` → `containerColor` 纯色弹窗 |
| 环境壁纸 `AmbientWallpaper` | `surface` 底色 + 3 个柔和光球漂移（供玻璃采样） | 仅绘制 `surface` 纯色底 |

**材质风格（`MaterialStyle`，全部基于 Miuix 的 `GlassStyle` / `GlassMaterial` 积木）**：

| 风格 | 玻璃样式 `style` | 玻璃材质 `material` |
| --- | --- | --- |
| 柔光玻璃 `SoftGlass`（默认） | 浅色 `GlassStyles.CommonMediumRegularLowLight`；深色 `GlassStyles.CommonMediumRegularDark` | `GlassMaterials.puredThinGlass(isDark)`（20dp 薄玻璃 + 三层柔和色彩） |
| 轻柔透砂 `SoftFrost` | 浅色 `GlassStyles.CommonMediumThinLow`；深色 `GlassStyles.CommonMediumThinHigh` | `GlassMaterial(blurRadius = 40.dp, first = PlusDarker 暗层, second = SoftLight 雾白 / 灰层, third = HardLight / SrcOver 磨砂层)` |

通用薄玻璃容器 `LuminaGlassContainer` 保留 `Fallback = Modifier.clip(RoundedCornerShape(cornerRadius)).background(MiuixTheme.colorScheme.surfaceContainer)`；`isDark` 来自 `LuminaTheme` 的 `ThemeMode.Dark` 判定，并由 spec 一并下发：

```kotlin
val spec = LocalLuminaGlassSpec.current
val surfaceModifier = if (spec.advanced) {
    modifier.glassPanel(
        backdrop = backdrop,
        shape = GlassShape(cornerRadius = cornerRadius),
        style = spec.style,
        material = spec.material,
        stroke = spec.stroke,
        shadow = GlassShadows.Regular,
        fallback = Modifier.clip(RoundedCornerShape(cornerRadius))
            .background(MiuixTheme.colorScheme.surfaceContainer),
    )
} else {
    modifier.clip(RoundedCornerShape(cornerRadius))
        .background(MiuixTheme.colorScheme.surfaceContainer)
}
```

- `isDark` 一律用 `colorScheme.background.luminance() < 0.5f` 判断（Miuix 没有 `MiuixTheme.isDark`）；全局 spec 的深浅色与 `AppThemeState.mode` 保持一致。
- `fallback` 是低端机/降级路径的纯色底，必须给；高级材质关闭就是把它当成正式路径。
- `GlassTextField` 不是玻璃自身，只是「适配玻璃表面的输入框」，必须包在 `LuminaGlassContainer` 里（见 `LuminaGlassInputBar`）。

### 2.4 玻璃使用白名单

| 场景 | 允许 | 封装 |
| --- | --- | --- |
| 顶栏 | `GlassTopAppBar` | `GlassPage` |
| 底部一级导航（消息 / 设置） | `GlassNavigationBar` | `LuminaBottomBar` |
| 悬浮主操作 | `GlassFloatingActionButton` | `LuminaGlassFab` |
| 底部悬浮操作条 | `GlassFloatingToolbar` | `LuminaGlassFloatingActionBar` |
| 顶栏 / 玻璃条里的图标按钮 | `GlassIconButton` | `LuminaGlassIconButton` |
| 聊天输入栏、自定义悬浮面板 | `glassPanel` + `GlassTextField` | `LuminaGlassContainer` / `LuminaGlassInputBar` |
| 确认 / 删除对话框 | `GlassDialog` + `GlassDialogButton` | `LuminaConfirmDialog` |

**禁止**：
- 在页面内容卡片、消息气泡上用任何玻璃组件（采样层内自采样，既贵又糊）。
- 在 feature 里 `import top.yukonga.miuix.kmp.glass.*` 或调用 `glassPanel`。
- 用 `if (show)` 包 `LuminaConfirmDialog` / `GlassDialog`——关闭动画需要组件保持组合，由 `show` 参数驱动显隐。
- 用 `android.widget.Toast` / `AlertDialog` / `PopupWindow` / Compose `Dialog`。

> 注：Miuix 0.9.5-beta03 尚未提供 `GlassCard`。内容卡片统一用 `LuminaCard`（Miuix `Card` + `surfaceContainer` 实色 + `PressFeedbackType.Sink`）。

---

## 3. 设计令牌（`LuminaTokens`）

位置：`core/designsystem/token/LuminaTokens.kt`。feature 层只允许引用令牌，不写散落魔法数字（单处一次性的偏移量除外）。

### 3.1 间距 `Spacing`

| 令牌 | 值 | 用途 |
| --- | --- | --- |
| `xs` | 4.dp | 图标与文字微距 |
| `sm` | 8.dp | 行内元素间距 |
| `md` | 12.dp | 列表项之间、按钮之间 |
| `lg` | 16.dp | 区块间隔、FAB 距边 |
| `xl` | 20.dp | 大区块 |
| `xxl` | 24.dp | — |
| `page` | 16.dp | 页面左右安全边距（所有页面统一） |
| `card` | 16.dp | 卡片默认内边距（`LuminaCard.insideMargin`） |

### 3.2 圆角 `Radius`

| 令牌 | 值 | 用途 |
| --- | --- | --- |
| `chip` | 12.dp | 小控件（未读徽标、tag） |
| `card` | 22.dp | 内容卡片（`LuminaCard`） |
| `input` | 28.dp | 输入栏 / 薄玻璃面板（`LuminaGlassContainer` 默认） |
| `sheet` | 28.dp | 对话框 / 底部面板 |

原则：内容圆角 ≤ 玻璃圆角，保持「玻璃在外、内容在内」的层级感。

### 3.3 尺寸 `Size`

| 令牌 | 值 | 说明 |
| --- | --- | --- |
| `TopBarCollapsed` | 64.dp | 顶栏收起态占位（状态栏以下），`GlassTopAppBar` 内部一致 |
| `TopBarLargeExtra` | 56.dp | 可展开顶栏的大标题额外高度 |
| `NavBarHeight` | 54.dp | 底部玻璃胶囊高度 |
| `NavBarHorizontal` | 20.dp | 导航胶囊左右边距 |
| `NavBarBottomGap` | 10.dp | 导航胶囊距底部安全区 |
| `NavClearance` | 12.dp | 列表内容额外避让 |
| `Avatar` | 46.dp | 会话头像圆 |
| `InputBar` | 60.dp | 输入条估算高度 |
| `ListGap` | 12.dp | 列表项垂直间距 |
| `BubbleMaxWidthFraction` | 0.78f | 聊天气泡最大宽度占比 |

### 3.4 动效时长 `Motion`

| 令牌 | 值 | 用途 |
| --- | --- | --- |
| `Fast` | 160 ms | 旧页淡出、微交互 |
| `Medium` | 240 ms | 新页淡入 + 缩放（`0.985 → 1.0`） |
| `Slow` | 360 ms | 保留给大范围转场 |
| `Ambient` | 24000 ms | 壁纸光球漂移一个往返 |
| `AuroraColor` | 6000 ms | 应用详情极光暖色 ↔ 冷色色板渐变半周期 |
| `AuroraDrift` | 12000 ms | 应用详情极光色团椭圆漂移半周期 |

### 3.5 透明度 `Alpha`

| 令牌 | 值 | 说明 |
| --- | --- | --- |
| `CardSurface` | 1.0f | 内容卡片实色（浅色纯白 / 深色 `#242424`），HyperOS 卡片观感 |
| `UserBubble` | 1.0f | 用户气泡（主色实色） |
| `AssistantBubble` | 1.0f | AI 气泡（surfaceContainer 实色） |

> 使用实色后，玻璃的采样内容来自 `AmbientWallpaper`（`surface` 底色 + 低透明度品牌蓝光球），卡片保持干净的白 / 深灰观感。

### 3.6 颜色

- 运行期颜色：**只读** `MiuixTheme.colorScheme`（`background` / `surface` / `surfaceContainer` / `onSurface` / `onSurfaceVariantSummary` / `primary` / `onPrimary` / `primaryContainer` / `onPrimaryContainer` / `tertiaryContainer` / `secondary` / `disabledOnSurface` / `outline` / `dividerLine` …）。
- `BrandSeed = Color(0xFF3482FF)`，只存在于 `LuminaTheme.kt` 作为动态取色种子（HyperOS 蓝）。
- `LuminaTokens.Tint`：设置图标彩色圆角方块调色板（feature 不能写裸色值，必须引用令牌）：
  `Blue #3482FF`、`Purple #8E6BFF`、`Green #2CB34A`、`Orange #FF9F0A`、`Red #FF453A`、`Teal #16B8C8`、`Gray #8E939B`。
- `checkUiConstraints` 禁止 `feature/` 出现 `Color(0x...)`。

---

## 4. 主题

- `AppThemeState(settings: AppearanceSettings, onChanged: (AppearanceSettings) -> Unit)`：`AppearanceSettings(themeMode = Light, autoDarkMode = true, dynamicColor = false, advancedMaterial = true, materialStyle = SoftGlass, predictiveBack = true, hapticFeedback = true)`。`ThemeMode = Light("浅色模式") | Dark("深色模式")`。
- `autoDarkMode = true`（默认）时 `effectiveDark(systemDark)` 取 `isSystemInDarkTheme()`，实际深浅色跟随系统；点浅色 / 深色预览卡调用 `selectManualMode(mode)` 会同时关闭自动切换并固定手动模式；`effectiveMode(systemDark)` 用于预览卡选中态。设置页入口在自动切换开启时显示「跟随系统」。
- 每个 setter 变化触发 `onChanged`，由 `AppearanceRepository` 写入 SharedPreferences `lumina_appearance`（键：`theme_mode / auto_dark_mode / dynamic_color / advanced_material / material_style / predictive_back / haptic_feedback`），重启后恢复。
- `LuminaTheme(state)` 按实际 `isDark` 计算并生成 `LuminaGlassSpec`（`buildLuminaGlassSpec`）通过 `LocalLuminaGlassSpec` 下发；同时通过 `LocalLuminaHaptics` 注入 `ViewLuminaHaptics`（由 `hapticFeedback` 控制）。
  - `dynamicColor = false`（**默认**）→ 直接 `MiuixTheme(colors = if (isDark) darkColorScheme() else lightColorScheme())`，即 HyperOS 原生配色：浅色 primary `#3482FF`、background 白 / surface `#F7F7F7`、surfaceContainer 白、secondaryContainer `#F0F0F0`；深色 primary `#277AF7`、background `#242424`、surface 黑 / surfaceContainer `#242424`、secondaryContainer `#434343`。
  - `dynamicColor = true` → `ThemeController(MonetLight / MonetDark, keyColor = BrandSeed #3482FF)`。
- `AmbientWallpaper`：底色取 `colorScheme.surface`，光球为主色蓝 + `onBackgroundVariant` 蓝灰，浅色 α 0.18 / 深色 α 0.26；**高级材质关闭时不绘制光球**，只留纯色底，避免与关闭玻璃后的界面割裂。
- `LocalAppThemeState` / `LocalLuminaGlassSpec` 均通过 `staticCompositionLocalOf` 下发。
- **系统栏**：`LuminaApp` 用 `SideEffect` 依据 `colorScheme.background.luminance()` 设置 `isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars`——应用内主题可以独立于系统切换，图标明暗必须跟应用配色走。
- 外观与交互设置已持久化（SharedPreferences `lumina_appearance`）；`LuminaApp` 启动时用 `AppGraph.appearanceRepository.current` 初始化 `AppThemeState`。

---

## 5. 字体排版

一律使用 `MiuixTheme.textStyles`，禁止自定义 `fontSize` / `fontWeight`（组件封装内部除外）。

| 场景 | 字阶 |
| --- | --- |
| 页面大标题 / 顶栏标题 | `GlassTopAppBar` 内置（无需指定） |
| 顶栏副标题 | 由 `GlassTopAppBar(subtitle = …)` 内置渲染 |
| 卡片标题（会话名、设置分区标题 `SmallTitle`） | `SmallTitle` / `title3` / `title4` |
| 正文（消息气泡、设置项主文案） | `body1` |
| 辅助说明（预览、描述、时间戳） | `body2` / `footnote1` |
| 按钮 / 对话框按钮 | `button` |
| 最小脚注（消息时间、空态提示） | `footnote2` |

- 分组标题用 Miuix `SmallTitle(text = "外观")` 放在卡片**外**、卡片上方。
- 设置行：左侧 `body1` 主文案 + 可选 `body2` 描述（`onSurfaceVariantSummary`），右侧值 `body1` 次色或 Miuix `Switch`。

---

## 6. 动效规范

| 场景 | 实现 | 时长 / 曲线 |
| --- | --- | --- |
| 一级 Tab 切换 | 全屏 `AnimatedContent`：按 Tab 方向 `slideInHorizontally(width/14) + fadeIn + scaleIn(0.988f)` togetherWith 反向轻移 + `fadeOut` | `Medium 240ms` 进入 / `Fast 160ms` 退出，`FastOutSlowInEasing` |
| 二级页进入 | 新页从右侧 22% 推入 + 延迟淡入，旧页左移 6% 视差 + 淡出 | `Slow 360ms` 推入 / `Medium+20ms` 视差 |
| 二级页返回 | 当前页向右滑出 24% + 淡出，下层页从左侧 8% 回位 + 淡入 | `Slow-20ms` 滑出 / `Medium` 淡入 |
| 底部导航显隐 | `AnimatedVisibility`：淡入 + 从底部 1/2 高度上移；隐藏时淡出 + 下移 1/3 | `Medium/Slow-40ms` 进入，`Fast` 退出 |
| 顶栏大标题收起 | `GlassTopAppBar(expandable, isContentScrolled, scrollBehavior)` 内置 | Miuix 默认 |
| 玻璃按钮按压 | Miuix 内置（FAB 回弹、IconButton 高亮） | Miuix 默认 |
| 内容卡片按压 | `Card(pressFeedbackType = PressFeedbackType.Sink)` | Miuix 默认 |
| 对话框进出 | `GlassDialog` 内置（底部升起 + 遮罩） | Miuix 默认 |
| 环境壁纸 | `AmbientWallpaper`：`rememberInfiniteTransition` 驱动 3 个径向渐变光球漂移 | `Ambient 24000ms`，`RepeatMode.Reverse` |
| 预测性返回手势 | `LuminaApp` 的 `PredictiveBackHandler`：当前页 `graphicsLayer` 跟手右移 28% + 缩放到 0.96 + 圆角 26dp 裁切；上一页垫底从 0.94 / α0.65 恢复到全尺寸并淡出 18% 压暗遮罩 | 跟手；取消回弹 `Medium 240ms`，`FastOutSlowInEasing` |
| 底部导航滑动切换 | `LuminaBottomBar` `detectHorizontalDragGestures` 按触点 x 命中导航项，跨项触发 `swipeTick` 触感并回调 `onSelect` | 即时 |
| 「正在思考」 | 三点 `TypingBubble`：`rememberInfiniteTransition` + `sin` 相位错开 alpha | 约 900ms 循环 |

约定：
- 新增转场只用 `LuminaTokens.Motion` 里的时长。
- 高频动画（壁纸、思考点）只把动画 `State` 读在 `draw` / `graphicsLayer` 阶段，避免每帧重组。
- 不要给玻璃表面叠加自写的缩放 / 透明度动画，交给 Miuix 组件。

---

## 7. 组件清单（designsystem）

| 组件 | 文件 | 签名要点 | 用途 |
| --- | --- | --- | --- |
| `GlassPage` | `component/GlassPage.kt` | `(title, subtitle, backdrop, scrollBehavior, isContentScrolled, modifier, expandable=true, reserveBottomNav=true, onBack=null, actions, topContent=null, topContentHeight=0.dp, floatingActionButton, bottomBar, overlay=null, content: (PaddingValues) -> Unit)` | 常规页面（主界面 / 设置 / 会话）的唯一骨架；`topContent` 为独立玻璃层，跟随顶栏高度贴在顶栏底部并计入内容顶部留白；`overlay` 放在所有玻璃层之上。首次引导使用 `LuminaOnboardingScaffold` |
| `LuminaScrollHeaderPage` | `component/LuminaScrollHeaderPage.kt` | `(title, titleAlpha: () -> Float, backdrop, isContentScrolled, modifier, reserveBottomNav=true, softRecordKey=null, softMustRecord=null, navigationIcon, actions, overlay: @Composable (GlassBackdrop) -> Unit, content: (PaddingValues) -> Unit)` | 可滚动大标题页面骨架（设置首页）：大标题与列表放在同一滚动内容里，和卡片一起滚动；不使用 `ExitUntilCollapsedScrollBehavior` 预折叠顶栏。采样层同时录制 Miuix 背板与 SoftGlass 背板（`softRecordKey` 标记数据/主题变化，`softMustRecord` 检测列表滚动），滚动后由 `isContentScrolled` 触发 Miuix 原生 `GlassTopAppBar`（`expandable=false`、紧凑高度、保留 `progressiveBlur` 原生渐进模糊带；`overlay` 位于顶栏之上，吸顶搜索栏不会被模糊带裁切）并按 `titleAlpha` 淡入居中标题；`overlay` 接收 SoftGlass 背板，放采样层之上的悬浮玻璃控件（如搜索框） |
| `LuminaGlassIconButton` | 同上 | `(onClick, icon: ImageVector, contentDescription, modifier, backdrop: Backdrop?=null, size=44.dp, enabled=true)` | 顶栏返回 / 操作图标（自动继承顶栏采样） |
| `LuminaGlassFab` | 同上 | `(onClick, backdrop, icon, contentDescription, modifier)` | 玻璃悬浮主按钮（主色） |
| `LuminaGlassFloatingActionBar` | `component/LuminaFloatingActionBar.kt` | `(text, onClick, backdrop, modifier, enabled, outSidePadding)` | 底部悬浮主操作条：`GlassFloatingToolbar` 主色玻璃胶囊 + 透明 Miuix `Button`，放在 `GlassPage.bottomBar` 插槽，避让导航栏与输入法 |
| `LuminaGlassContainer` | 同上 | `(backdrop, modifier, cornerRadius=Radius.input, content: BoxScope.() -> Unit)` | 通用玻璃容器（全局 spec：默认 `puredThinGlass`，关闭高级材质退化为纯色） |
| `LuminaBottomBar` | 同上 | `(backdrop, items: List<LuminaNavItem>, selectedIndex, onSelect, modifier)` | 底部玻璃胶囊导航；支持点击与横向滑动切换，点击 `click`、跨项 `swipeTick` 触感 |
| `LuminaHaptics` / `LocalLuminaHaptics` | `feedback/LuminaHaptics.kt` | `click() / toggle() / swipeTick() / longPress()`；`ViewLuminaHaptics` 读取 `themeState.hapticFeedback` | 统一触感反馈，关闭开关时不调用系统触感；组件通过 `LocalLuminaHaptics.current` 获取 |
| `LuminaConfirmDialog` | 同上 | `(show, onDismissRequest, backdrop, title, summary, confirmText="确定", dismissText="取消", destructive=false, onConfirm)` | 玻璃确认 / 危险操作对话框 |
| `LuminaThemePreviewCard` | `component/LuminaThemePreview.kt` | `(mode: ThemeMode, selected: Boolean, onClick: () -> Unit, modifier = Modifier)` | 浅色 / 深色主题预览卡（选中主色描边 + 留白 + 主色标签；`selectable` 单选语义） |
| `LuminaCard` | `component/LuminaCard.kt` | `(modifier, onClick:(()->Unit)?=null, insideMargin=Spacing.card, cornerRadius=Radius.card, content: ColumnScope.() -> Unit)` | 内容卡片（`surfaceContainer` 实色 + Sink 按压） |
| `LuminaGlassInputBar` | `component/LuminaGlassInputBar.kt` | `(backdrop, value, onValueChange, onSend, modifier, placeholder="给 Lumina 发消息…", isGenerating=false, onStop=null, attachmentPath=null, onPickPhoto={}, onClearAttachment={})` | 聊天输入栏：`LuminaGlassContainer` + `GlassTextField` + 可选待发送图片缩略图 + 玻璃发送键；生成中按钮切换为停止（`MiuixIcons.Close`） |
| `LuminaMarkdown` | `component/LuminaMarkdown.kt` | `(text, modifier)` | AI 气泡内轻量 Markdown：段落、标题、列表、引用、围栏代码块（语言标签 + 透明复制按钮）、行内粗体/删除线/代码/链接 |
| `LuminaActionDialog` | `component/LuminaDialogs.kt` | `(show, onDismissRequest, backdrop, title, actions: List<LuminaDialogAction>, onAction)` | 玻璃操作列表弹窗（会话「更多」：重命名 / 删除） |
| `LuminaAvatar` | `component/LuminaAvatar.kt` | `(size, presetIndex, photoPath=null, modifier)` | 圆形头像：优先本地相册照片（`BitmapFactory.decodeFile`），否则 6 个 emoji 渐变预设（🌙🦊🍀🌤🌸🌊） |
| `LuminaIconTile` | `component/LuminaListRow.kt` | `(icon: ImageVector, tint: Color, size=34.dp)` | 设置彩色圆角方块图标（圆角为边长 30%，白色图标） |
| `LuminaListRow` | `component/LuminaListRow.kt` | `(title, modifier, subtitle=null, value=null, valueModifier=Modifier, titleColor=null, valueColor=null, leading=null, showChevron=false, onClick=null)` | 设置列表行：可点击时使用 Miuix `BasicComponent`（`startAction` / `endActions` + 整行按压反馈）；纯展示行保留静态 `Row`。左图标/自定义 leading + 标题（有 subtitle 用 `title3`，否则 `body1`）+ 可选右侧值 + 箭头 |
| `LuminaSwitchRow` | `component/LuminaListRow.kt` | `(title, summary, checked, onCheckedChange, modifier=Modifier)` | 开关设置行：Miuix `BasicComponent`（标题 + 说明 + 整行点击切换）+ `endActions` 内 Miuix `Switch`，替代各页手写 `Row + Switch` |
| `LuminaSearchField` | `component/LuminaSearchField.kt` | `(state: TextFieldState, modifier, placeholder="搜索系统设置项", readOnly=false, onKeyboardAction=null, interactionSource=null)` | 设置搜索框：Miuix `TextField(state=…)`，圆角 23dp，背景 `secondaryContainer`，聚焦主色描边；前 Search，有内容且非只读时后 Clear（`state.clearText()`）；支持只读展示态与键盘搜索动作 |
| `LuminaGlassSearchField` | `component/LuminaGlassSearchField.kt` | `(state: TextFieldState, backdrop, softBackdrop=null, modifier, placeholder="搜索", readOnly=false, onKeyboardAction=null, interactionSource=null, fieldModifier=Modifier)` | 悬浮玻璃搜索框（高 48dp、圆角 24dp，取 `LuminaTokens.Size.SearchFieldHeight`）：高级材质开启时用 SoftGlass `drawBackdrop` 绘制连续胶囊（按 `SoftGlass→SOFT`、`SoftFrost→FROSTED` 映射，`ThemeFill + BrightTone`，实时折射搜索框下方的内容与边光），内层保留 Miuix `GlassTextField` 的输入/焦点/清除逻辑；高级材质关闭或无 SoftGlass 背板时回退 `LuminaGlassContainer`。普通态作为 `LuminaScrollHeaderPage.overlay` 与列表一起滚动，到达紧凑顶栏下方后吸顶保持可见（Nexio 设置页行为），搜索激活态放在 `LuminaGlassSearchLayer.overlay` 中；`fieldModifier` 用于给内部输入框挂 `focusRequester` |
| `LuminaGlassSearchLayer` | `component/LuminaGlassSearchLayer.kt` | `(alpha=1f, softRecordKey=null, softMustRecord=null, content: @Composable () -> Unit, overlay: @Composable (LayerBackdrop, GlassBackdrop) -> Unit)` | 全屏搜索页玻璃壳：把 `AmbientWallpaper + content` 同时录进 Miuix 背板与 SoftGlass 背板并按 `alpha` 淡入（`graphicsLayer{alpha}.layerBackdrop().softLayerBackdrop(...)`），再把两个背板交给 `overlay` 渲染 SoftGlass 搜索框 / Miuix 圆形玻璃关闭钮，避免激活搜索后玻璃退化为纯色块；`softRecordKey` / `softMustRecord` 让搜索结果与滚动实时重录；feature 层不自行创建或录制 backdrop |
| `LuminaOnboardingScaffold` | `component/LuminaOnboardingScaffold.kt` | `(modifier, showBack=false, onBack, primaryText=null, primaryEnabled=true, onPrimaryClick, showArrow=false, arrowEnabled=true, arrowAlpha=1f, onArrowClick, dimOverlay=0f, content)` | 首次引导专用骨架（不依赖 `GlassPage`）：极光渐变背景 + 内容录进内部 `rememberLayerBackdrop()` 采样层，左上玻璃返回键、底部 `LuminaGlassFloatingActionBar` 主胶囊、欢迎页 76dp 圆形玻璃箭头（自绘普通右箭头）浮在采样层之上；高级材质关闭时玻璃退化为纯色；深浅色极光色板仅允许在此组件内固定 |
| `LuminaOnboardingWelcomeHero` | `component/LuminaOnboardingScaffold.kt` | `(title, subtitle, alpha, modifier)` | 欢迎页品牌字：随入场 `alpha` 放大淡入的大号「Lumina」（浅色主题蓝紫粉渐变、深色主题浅紫粉渐变，粗体 + 柔光投影）+ 标题后方随极光缓慢呼吸的柔光光晕 + 延迟淡入的小字副标题（中英双语由 `AppText` 提供） |
| `LuminaHeroDetailPage` | `component/LuminaHeroDetail.kt` | `(title, titleAlpha, auroraAlpha, backdrop, onBack, modifier, content: BoxScope.() -> Unit)` | 动态极光详情页骨架：底层「页面底色 + 极光（`auroraAlpha` 控制淡出）+ 内容」录制进 `backdrop`；极光在粉紫暖色与蓝紫冷色两套色板间以 6s 半周期渐变、色团 12s 漂移，随滚动淡出为纯页面底色；顶栏完全使用 Miuix 原生 `GlassTopAppBar`（`progressiveBlur`、始终悬浮的圆形玻璃返回键、居中标题 `titleAlpha`、渐进模糊带），透传全局 `style / material / stroke` |
| `LuminaRepoSheet` | `component/LuminaRepoSheet.kt` | `(show, onDismissRequest, backdrop, onOpenGithub, onOpenGitee)` | 底部项目仓库玻璃弹层：`GlassBottomSheet` + 居中标题「项目仓库」+ GitHub / Gitee 圆形矢量图标入口 + 全宽「完成」按钮 |
| `LuminaHeroWordmark` | `component/LuminaHeroDetail.kt` | `(text, modifier)` | 紫粉蓝渐变品牌字（深浅色两套渐变，designsystem 内固定色值） |
| `LuminaInfoDialog` | `component/GlassPage.kt` | `(show, onDismissRequest, backdrop, title, summary, confirmText="知道了")` | 单按钮信息弹窗（`GlassDialog` + 全宽主按钮），应用详情只读说明 |
| `LuminaEditDialog` | `component/LuminaDialogs.kt` | `(show, onDismissRequest, backdrop, title, label, initialValue, confirmText="确定", validate: ((String)->String?)?=null, onConfirm: (String)->Unit)` | 单行文本编辑玻璃弹窗（Miuix TextField + GlassDialogButton）；可选 `validate` 校验失败时显示错误提示并阻止关闭 |
| `LuminaOptionDialog` | `component/LuminaDialogs.kt` | `(show, onDismissRequest, backdrop, title, options, selectedIndex, onSelect: (Int)->Unit)` | 单选列表玻璃弹窗（Miuix BasicComponent + RadioButton，最高 420dp 可滚动） |
| `LuminaDropdownOption` / `LuminaDropdownState` / `rememberLuminaDropdownState` | `component/LuminaDropdown.kt` | `(text, summary=null)`；`expanded`、`anchor`；`rememberLuminaDropdownState()` | Miuix 锚定式玻璃下拉菜单状态与选项模型（`GlassPopupAnchor`，记录窗口坐标） |
| `Modifier.luminaDropdownAnchorRow` / `Modifier.luminaDropdownAnchorValue` | `component/LuminaDropdown.kt` | `(state)` | 设置行锚点（`glassPopupAnchorRow` + `boundsInWindow`）与右侧值锚点（`glassPopupAnchorValue`） |
| `LuminaDropdownPopup` | `component/LuminaDropdown.kt` | `(state, backdrop, options, selectedIndex, onSelect: (Int)->Unit, modifier)` | Miuix `GlassDropdownPopup` + `GlassPopupItem` 玻璃下拉弹层：锚定设置行附近、圆角毛玻璃、选中项主色文字 + 对勾、可带副说明；放在 `GlassPage` 的 `overlay` 槽（位于所有玻璃层之上） |
| `LuminaAvatarPickerDialog` | `component/LuminaDialogs.kt` | `(show, onDismissRequest, backdrop, title, nickname, presetIndex, photoPath, onSelectPreset, onPickPhoto, onReset)` | 头像更换玻璃弹窗（6 预设 + 从相册选择 + 恢复默认） |
| `LuminaNewChatDialog` | `component/LuminaDialogs.kt` | `(show, onDismissRequest, backdrop, prompts, selectedPromptId, onSelect, onConfirm)` | 新建对话单选弹窗（普通对话 / 已保存角色提示词，列表最高 320dp 可滚动；底部取消 / 开始对话） |
| `AmbientWallpaper` | `wallpaper/AmbientWallpaper.kt` | `(modifier)` | 不透明柔光壁纸（玻璃采样源） |

另：`AppTab`（`core/navigation`）枚举一级入口 `Messages("消息", MiuixIcons.Messages)` / `Settings("设置", MiuixIcons.Settings)`。

### 图标

- 统一 `MiuixIcons.<Name>`（`top.yukonga.miuix.kmp.icon.MiuixIcons`），扩展属性需逐个导入：`import top.yukonga.miuix.kmp.icon.extended.Send`。
- 已核对可用：`Messages` / `Settings` / `Send` / `Add` / `Delete` / `Back` / `Search` / `More` / `Edit` / `Copy` / `Refresh` / `Theme` / `ChevronForward` / `ChevronBackward` / `Clear` / `Close` / `Info` / `ContactsCircle` / `Contacts` / `Photos` / `Image` / `Lock`。
- 不使用 `androidx.compose.material.icons.*`。

---

## 8. 页面规范

### 8.1 全局导航

- 底部玻璃导航固定两项：**消息**（左）、**设置**（右），由 `AppTab` 枚举驱动 `GlassNavigationBar`；支持点击与横向滑动切换（滑动跨项触发轻刻度触感）。
- 一级页：`expandable = true` 大标题顶栏 + 底部导航可见；设置搜索激活期间隐藏底部导航。
- 二级页（会话页）：全屏进入，`expandable = false`，无底部导航，顶栏左侧自动出现玻璃返回键。
- 系统返回：先退二级页，再回「消息」Tab。开启「预测性返回」时由 `PredictiveBackHandler` 跟手预览上一页（上一页按目标层级垫底渲染，底部导航随预览高亮），关闭时走 `BackHandler` 普通转场；根消息页仍交给系统退出预测返回。

### 8.2 消息页 `feature/messages`

- `GlassTopAppBar`：「消息」/「与 AI 的对话」。
- 顶部玻璃栏左侧返回键，标题与副标题居中；大标题收起后顶栏下沿绘制 `surfaceContainer` 垂直渐变遮罩（`GlassPage(topBarScrim=…)`，高度 = 状态栏 + 收起高度 + 30dp，0–74% 实色 → 100% 透明），防止列表内容透出顶栏。
- 会话卡 `LuminaCard(onClick)` + 叠加在兄弟层的 `IconButton`（More）：**禁止**把可点击 `IconButton` 放进可点击 `LuminaCard` 内部（会吞掉卡片点击）；卡片右侧内边距 `Spacing.card + 34.dp` 给更多按钮留位。
- 会话卡：46dp 圆形头像（首字母，`primaryContainer`）+ 会话名 +（角色会话时）预览上方主色标签「角色 · 角色名」+ 预览单行省略（生成中显示「正在回复…」）+ 右侧时间；更多操作弹 `LuminaActionDialog`（重命名 / 删除），删除前弹 `LuminaConfirmDialog`（红色 destructive）。
- 空态：`EmptyMessagesCard`。
- FAB 与空态按钮：`Add` → 弹 `LuminaNewChatDialog`「新建对话」，默认选中「普通对话」（使用 Lumina 默认助手），可单选已保存的角色提示词；确认后 `repository.createSession("新对话", selectedPrompt)` 并直接进入会话页；打开弹窗时重置为普通对话。
- 列表最后一项需避让底部导航（`GlassPage` 底部 padding 已含）。

### 8.3 会话页 `feature/chat`

- 顶栏：居中标题（会话名，首条用户消息自动改名）、副标题保持单行（角色会话为「角色名 · 模型」，普通会话为「模型名」，无模型时回退服务商名；过长模型名只保留尾部 16 字，避免 `GlassTopAppBar` 副标题折行撑高顶栏）、顶栏遮罩随 `listState.canScrollBackward` 淡入、右侧 `More` 聚合菜单（消息搜索 / 清空对话确认框，destructive）。
- 消息列表：用户气泡右对齐（`primary` / `onPrimary`，实色），AI 分段消息左对齐（`surfaceContainer`，实色），最大宽度 78%；时间戳**每组消息上方居中**（`footnote2`），组内分段间距 8dp、组间由时间戳自然分隔；AI 消息支持 `LuminaMarkdown` 渲染。
- 发送照片：输入栏左侧 `MiuixIcons.Photos` 打开系统照片选择器（`PickVisualMedia`），选图后经 `ChatImageStore` 降采样至最长边 1280、JPEG 85 存入 `filesDir/chat_images/`，缩略图显示在输入栏上方（可点 `Close` 移除）；可只发图片或图文同发。用户气泡内展示圆角照片（最大宽 220dp / 高 260dp）。发送给模型时转为 OpenAI 多模态 `content` 数组（`text` + `image_url` data URL），历史图片按预算随上下文携带；会话预览纯图片显示 `[图片]`，清空 / 删除会话时同步清理照片文件。
- 状态：流式生成中的分段带「正在输入」状态；气泡支持**长按整条复制**（震动 + 系统剪贴板提示），含围栏代码块的消息保留代码块自带复制按钮；失败时若有已生成内容，**原地保留已输出文本**：流式半成品气泡在文本下方采用 `error` 9% 浅红底错误块 + `MiuixIcons.Info` 图标 + 红色错误文案（含「已自动重试 N 次」），若已有完整分段则在末尾追加同样的错误气泡；仅在完全无内容时才显示纯错误气泡，不提供手动重试按钮；停止后只在气泡下方显示「已停止生成」；尚有后续分段时最后一段在输入栏上方，结束后完整展示。
- 自动重试与 Snackbar：`ChatEngine.notices` 推送重试状态，`ChatScreen` 在内容层底部（输入栏上方、`.imePadding()`）挂 Miuix `SnackbarHost`，`SnackbarDuration.Short` 短暂展示「请求失败，正在自动重试（n/5）…」「重试成功」「生成中断，已保留已生成内容」「已自动重试 5 次，仍然失败」；`collectLatest` 保证新提示立即替换上一条。重试等待期间保留旧半成品，仅在新一次尝试首次产生新内容时替换。
- 「正在回复」：流式请求已发出但首个分段尚未落地时在列表末尾显示三点 `TypingBubble`；启用 MCP 且模型调用工具时，工具调用记录以可展开的 `ToolCallCard` 持久展示在 AI 气泡内（调用中转圈 / 已完成绿色对勾与耗时 / 失败红色错误；点击展开参数与返回结果，点击带触感反馈），卡片随消息记录持久化。
- 工具调用失败回传：MCP 工具错误转为工具结果文本交给模型继续作答；模型最多连续 5 轮工具调用，超出后保留已有内容并显示错误气泡。
- 输入栏：`bottomBar` 插槽 = `LuminaGlassInputBar` + `windowInsetsPadding(navigationBars ∪ ime)` + `padding(horizontal = 16, vertical = 8)`；生成中输入键变停止按钮（`MiuixIcons.Close` + `error` 色），空闲时可发送时发送键为 `primary` 主色、空草稿时回退默认色并降低透明度（`LuminaGlassIconButton.iconTint`）；左侧相册按钮 + 玻璃输入框 + 发送键；普通会话 placeholder 为「给 Lumina 发消息…」，角色会话为「给角色名发消息…」。
- 滚动与键盘：`LazyColumn` 加 `.imePadding()`；首次进入会话自动滚到底；`LaunchedEffect(messages.size, lastMessage?.content?.length, showTyping, imeVisible)` 在 `!didInitialScroll || justSentByUser || isAtBottom` 时滚到底；用户上滑不在底部时右下显示玻璃圆钮（`MiuixIcons.ChevronForward` 旋转 90°），点击平滑滚到底。

### 8.4 设置中心 `feature/settings`

参照 HyperOS 设置页：大标题 + 搜索框 + 白卡分组 + 彩色圆角图标。

**数据源（强制）**：`SettingsCatalog.kt` 是唯一注册表。
- `enum SettingsPage(title, subtitle)`：`Main("设置")`、`Profile("我的信息","头像、昵称与账号资料")`、`Personalization("应用个性化","主题、材质、交互与触感")`、`ModelService("模型服务","服务商、模型与连接测试")`、`McpServers("MCP 服务","连接服务器并管理工具")`、`RolePrompts("角色提示词","管理角色扮演提示词")`、`Chat("对话设置","回复方式与消息存储")`、`Proactive("主动消息","随机时间主动发消息")`、`LiveNotification("实况通知","回复进度与系统权限")`、`Feedback("问题反馈","交流群、反馈与开发进度")`、`AppDetail("应用详情","版本与基础信息")`。
- `data class SettingItem(id, page, title, summary, keywords, icon?, iconTint, targetPage?)`。
- `items` 当前 51 项：主入口 11（Profile / Personalization / ModelService / McpServers / RolePrompts / Chat / Proactive / LiveNotification / Update / Feedback / AppDetail）+ Profile 5（头像 / 昵称 / 邮箱 / 性别 / 国家或地区）+ Personalization 7（主题 / 自动切换深色模式 / 高级材质 / 材质风格 / 动态取色 / 预测性返回 / 触感反馈）+ ModelService 8（服务商 / API 地址 / API Key / 主模型 / 获取模型 / 沿用主模型 / 视图模型 / 测试连接）+ Chat 4（分段回复 / 回车发送 / 时间感知 / 消息存储）+ Proactive 9（主动消息总开关 / 会话选择 / 发送频率 / 免打扰 / 通知开关 / 通知权限 / 省电策略 / 立即试一次 / 发送记录）+ LiveNotification 4（AI 回复实况通知 / 通知权限 / 实况通知权限 / 测试实况通知）+ AppDetail 3（版本 / 包名 / 接受测试版）。
- `sections` 六组白卡（各卡片之间 16dp 留白，不显示分组标题）：账号资料 `ID_PROFILE`；AI 服务 `ID_MODEL_SERVICE / ID_MCP_SERVERS`；对话体验 `ID_ROLE_PROMPTS / ID_CHAT / ID_PROACTIVE`；外观与提醒 `ID_PERSONALIZATION / ID_LIVE_NOTIFICATION`；问题反馈单独一张卡 `ID_FEEDBACK`；关于 `ID_UPDATE / ID_APP_DETAIL`。
- **新增设置项必须先注册进 `items` 并补齐中英文 `keywords`**；页面与搜索共用同一份数据，天然可被搜到。

**8.4.1 设置首页 `SettingsScreen(backdrop, themeState, onOpenPage, onSearchActiveChange)`**
- 使用 `LuminaScrollHeaderPage`（`reserveBottomNav=true`）：`title="设置"`，`titleAlpha` 由 `listState` 滚动偏移计算（约 20dp 起淡入、24dp 内淡完；大标题在 0~20dp 滚动区间先淡出，避免滚入顶栏后与紧凑标题重影）；`isContentScrolled = firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 20dp`。大标题「设置」（`MiuixTheme.textStyles.title1`）、搜索栏占位与下方设置卡片同处一个 `LazyColumn`，滚动时同步移动，不再先单独折叠顶栏；搜索栏与首张卡片间距为列表 `verticalArrangement = spacedBy(16dp)`。滚动后原生 `GlassTopAppBar` 才显示紧凑居中标题与渐进模糊带（材质样式由全局 `LocalLuminaGlassSpec` 下发，高级材质关闭时退化为纯色带）。
- **搜索形变（HyperOS 搜索页）**：普通态 `LuminaScrollHeaderPage.overlay` 中渲染只读 `LuminaGlassSearchField`（`placeholder="搜索设置"`，玻璃胶囊，位于采样层之外）+ 透明 clickable 覆盖层；其纵向位置由 `listState` 滚动偏移与表头占位反推的静止坐标驱动 `Modifier.offset { }`：静止时随列表同步上移，到达紧凑顶栏下方（statusTop + TopBarCollapsed）后吸顶保持可见，内容从其下方滚过。
  - 点击后 `searchActive=true`，`progress = animateFloatAsState(tween(320, FastOutSlowInEasing))`：同一枚 `LuminaGlassSearchField` 在顶层浮层通过 `offset + width` 从当前列表内位置（`inlineRect`，滚动后点击也连续）**平滑上移并收窄**至顶部（`statusBarTop + 12dp`，宽 = 屏宽 − 16dp×2 − 44dp 关闭钮 − 10dp 间距）；右侧 44dp `LuminaGlassIconButton`（`MiuixIcons.Close`）从右侧滑入；底层设置页 `graphicsLayer { alpha = 1f - progress }` 淡出。
  - 搜索态整体由 `LuminaGlassSearchLayer` 承载：采样层为 `AmbientWallpaper + SearchBody`（独立 backdrop，按 `progress` 淡入），玻璃搜索框与玻璃关闭按钮位于 overlay 中，直接采样搜索页壁纸与滚过搜索框下方的内容，**激活态不再退化为纯色 `LuminaSearchField` / `colors.surface` 铺底**；内部 `imePadding()` 适配键盘，进入后延迟请求焦点并调 `keyboardController.show()` 自动弹键盘。
  - 关闭方式：圆形 X、系统返回（`BackHandler`）、点击结果跳转、切换 Tab；退出时把非空关键词写入历史、清空输入、清焦点并收起键盘，通知 `LuminaApp` 恢复底部导航。
- 搜索内容：
  1. 关键词为空 → 「搜索记录」`SmallTitle` + `FlowRow` 流式白色胶囊 chips（`surfaceContainer`，圆角 22dp，内边距 20dp × 11dp；点击即写入输入框并搜索）+ 有历史时居中「清除搜索记录」。
  2. 关键词非空 → 「搜索结果 · N」+ `LuminaCard` 结果行（图标、标题命中词用 `AnnotatedString` 主色文字 + 浅色底高亮、副标题「设置 › 页面名 · summary」、箭头，点击带触感先写历史再 `openItem`）；无结果显示 `EmptySearchCard`。
- **搜索历史**：`SearchHistoryRepository`（`AppGraph.searchHistoryRepository`）持久化到 SharedPreferences `lumina_search_history`（key `history`，JSON 数组，最多 12 条，置顶去重）；首次启动种子「主题 / 深色模式 / 高级材质 / 柔光玻璃 / 版本 / 头像」；点击历史、键盘搜索动作、点击结果、关闭搜索时写入。
- 普通态（`progress == 0`）：`query` 为空，按 `sections` 渲染五张独立白卡（`LazyColumn` 卡片间距 16dp）：第一组 `ProfileRow`（`LuminaAvatar` 52dp + 昵称 `title3` + 副标题「账号、头像与个人资料」+ Chevron）；其余四组 `EntryRow`（`LuminaIconTile` + `body1` 标题 + 右侧动态值 + Chevron）。动态值：应用个性化→自动切换开启显示「跟随系统」，否则显示手动 `themeState.mode.label`、模型服务→`config.provider.label`、MCP 服务→已添加数量（`N 个` / `未添加`）、角色提示词→已保存数量（`N 个` / `未创建`）、实况通知→开启状态（`已开启` / `已关闭`）、应用详情→`BuildConfig.VERSION_NAME`。
- 图标与配色回退按 page：Profile→ContactsCircle + Tint.Teal；Personalization→Theme + Tint.Purple；ModelService→Lock + Tint.Teal；McpServers→Link + Tint.Teal；RolePrompts→Create + Tint.Orange；Chat→Messages + Tint.Blue；LiveNotification→Update + Tint.Green；AppDetail→Info + Tint.Gray。

**8.4.2 二级页（均 `expandable=false`、`reserveBottomNav=false`、`onBack`，共用 `settingsSubBackdrop`）**
- `ProfileScreen`「我的信息」：参照 HyperOS「我的信息」页，`GlassPage(expandable=false, reserveBottomNav=false, onBack)` 固定顶栏 + 分组卡片；行直接使用 Miuix `BasicComponent`，分组标题用 Miuix `SmallTitle`。
  - **基础资料**卡：头像（右侧 40dp `LuminaAvatar` + Chevron）、昵称（值 + Chevron）。
  - **详细资料**卡：邮箱（值 + Chevron）、性别（值 + Chevron）、国家或地区（值，无 Chevron）。
  - 所有选项与输入弹窗均为 Miuix 原生组件 + 玻璃弹窗（`LuminaDialogs.kt`，feature 不直接接触 `.glass.`）：
    - 头像 → `LuminaAvatarPickerDialog`（6 个预设圆形头像 + Miuix `TextButton`「从相册选择 / 恢复默认」）。
    - 昵称 / 邮箱 → `LuminaEditDialog`（Miuix `TextField(state: TextFieldState)` + `GlassDialogButton` 取消/确定）。
    - 性别 / 国家或地区 → `LuminaOptionDialog`（Miuix `BasicComponent` 行 + `RadioButton` 单选，可滚动）。
  - 改动即时写入 `UserProfileRepository`（无独立保存按钮）；相册图由 `saveAvatarToInternalStorage` 降采样最大边 720、JPEG 90 存入 `filesDir/avatars/` 并清除旧文件。
- `PersonalizationScreen`（副标题「主题、材质、交互与触感」）：`GlassPage(expandable=false, reserveBottomNav=false, onBack)` + `LazyColumn`，按分区展示：
  1. **外观**：浅色 / 深色两张 `LuminaThemePreviewCard` 并排（`Row` + `weight(1f)`），选中态反映实际生效模式；自动切换开启时下方居中显示「当前跟随系统：浅色 / 深色」；点击预览卡调用 `selectManualMode(mode)` 并关闭自动切换。其下**自动切换深色模式**卡片：`LuminaSwitchRow`（说明「跟随系统深浅色自动切换；手动选择主题会关闭自动切换」，默认开）。
  2. **材质与色彩**：**高级材质** `LuminaSwitchRow`（说明「系统全局增加模糊等渲染效果，提供更细腻的视觉质感」，默认开）+ **材质风格** 行（`LuminaListRow` + 锚定该行的 Miuix `GlassDropdownPopup`，选项「柔光玻璃 / 轻柔透砂」带材质说明，选中项主色文字 + 对勾）；**动态取色** `LuminaSwitchRow`（说明「以品牌蓝为种子生成莫奈配色；关闭时使用 HyperOS 默认配色」）。
  3. **交互**：**预测性返回** `LuminaSwitchRow`（说明「返回手势跟手预览上一页，松手完成返回；关闭后使用普通返回动画」，默认开）+ **触感反馈** `LuminaSwitchRow`（说明「点击、切换开关与滑动底栏时提供轻微振动反馈」，默认开）。
- 所有开关与下拉选择即时写入 `ThemeState` 并持久化；高级材质关闭时所有玻璃组件 `backdrop = null`、`glassPanel` 退化为 `fallback` 纯色、`AmbientWallpaper` 只画 `surface` 纯色底。
- 触感覆盖：`LuminaGlassIconButton` / `LuminaGlassFab` / `LuminaGlassFloatingActionBar` / `LuminaListRow` / `LuminaSwitchRow` / `LuminaThemePreviewCard` / `LuminaCard` / `LuminaDropdownPopup` / 各玻璃弹窗与选项 / Markdown 代码块复制 / 聊天长按复制 / 工具卡片展开 / 消息页更多与新建 / 设置搜索（输入、历史词、清除历史、结果跳转、关闭）/ 我的信息行 / 主动消息行与清空记录 / 实况通知行 / 开源许可链接 / 角色提示词与 MCP 按钮 / 底栏点击与横向滑动；`LuminaListRow.onClick` 内部已统一触发一次 `click()`，调用方不要重复调用。
- `ModelServiceScreen`「模型服务」：两个 `SmallTitle` 分组卡片（模型配置 / 视图模型），全部使用 `LuminaCard` + `LuminaListRow` + `LuminaSwitchRow`（Miuix `BasicComponent` + `Switch`）+ `LuminaDropdownPopup` / `LuminaEditDialog` / `LuminaInfoDialog`；页面底部 `GlassPage.bottomBar` 放置与「检查更新」同款的 `LuminaGlassFloatingButton`「测试连接」（测试中显示「测试中…」并禁用，避让导航栏）：
  - **模型配置**卡：服务商（右侧当前服务商；点击打开锚定在该行附近的 Miuix `GlassDropdownPopup` 玻璃下拉菜单，四项均带服务说明，选中项主色文字 + 对勾；切换后自动恢复该服务商独立保存的 API 地址、主模型、视图模型与密文 Key；MiMo 默认 `https://api.xiaomimimo.com/v1` + `mimo-v2.6-flash`，请求关闭 `thinking`、测试连接用 `max_completion_tokens`）、API 地址、API Key（显示「未设置」或「已加密保存 ····尾 4 位」，留空保存保持不变；Android Keystore AES-256-GCM 加密，仅密文落盘）、主模型、获取模型（点击用当前 API 地址与 Key 请求 `GET {baseUrl}/models`，无需先填写主模型；拉取中右侧显示「获取中…」并避免重复请求；成功后弹出带搜索框的 `LuminaOptionDialog`「选择主模型」，单选即写回主模型；地址或 Key 缺失、空列表与请求失败均用 `LuminaInfoDialog` 展示中文原因）。
  - **视图模型（识图）**卡：「沿用主模型」`LuminaSwitchRow`（开启时视图模型留空并沿用主模型；关闭时若为空自动填入服务商默认视图模型：硅基流动 `Qwen/Qwen2.5-VL-72B-Instruct`、MiMo `mimo-v2.6-flash`、DeepSeek / 自定义为空）。开启时视图模型行只展示「当前沿用主模型：xxx」；关闭时可点击单独编辑「视图模型」，留空不覆盖（需填非空模型名）。附说明：发送照片或上下文含图片时自动切换到视图模型。
  - **连接测试**（底部悬浮按钮）：点击后发送一次真实最小请求，非 MiMo 为 `stream=false, max_tokens=1`；MiMo 为 `max_completion_tokens=1, thinking disabled`，弹 `LuminaInfoDialog` 显示「连接成功 · 延迟 N ms · 模型回复：…」或中文错误；配置无效时提示缺哪一项，不发起网络请求。
  - 页尾 Keystore 密文说明。
- `ChatSettingsScreen`「对话设置」：只放聊天体验选项：
  - **分段回复**开关：`LuminaSwitchRow`（Miuix `BasicComponent` + `Switch`），说明「长回复按段落 / 句子拆成多条消息，像微信一样逐条出现；代码块不会被拆开。」
  - **回车发送**开关：`LuminaSwitchRow`，说明「开启后回车发送，关闭时换行」（`AiSettingsRepository.sendOnEnter`，默认关闭，SharedPreferences `lumina_ai_settings / send_on_enter`）；开启时输入框 `imeAction=Send` 且拦截 Enter / NumPadEnter 直接发送，关闭时回车按默认行为换行。
  - **时间感知**开关：`LuminaSwitchRow`，说明「对话时把当前系统时间注入提示词，让 AI 知道今天几号与现在几点」（`AiSettingsRepository.timeAwareness`，默认开启，SharedPreferences `lumina_ai_settings / time_awareness`）；开启后 `ChatEngine` 每次生成时用 `clock()` 格式化「yyyy年M月d日 星期X HH:mm（时区，UTC±hh:mm）」追加到系统提示词末尾（普通对话与角色对话均生效）。
  - **消息存储**：本地 JSON 自动保存；发送的照片压缩后存 `filesDir/chat_images/`，删除 / 清空会话时一并清理。
  - 页尾照片发送说明（需模型支持多模态输入）。
- `McpServersScreen`「MCP 服务」：`GlassPage(expandable=false, reserveBottomNav=false, onBack)`，同一页面内切换列表与新建/编辑页（`BackHandler` 返回列表）。
  - **服务器列表**：顶部说明（Streamable HTTP、允许局域网明文 `http://`、`127.0.0.1` 指手机自身）；空状态卡片 +「新建服务器」主按钮；右下 `LuminaGlassFab`（`Add`）。条目卡片 `LuminaCard` 内 `LuminaListRow`（名称、地址、右侧状态「未连接 / 连接中… / N 个工具 / 连接失败」+ 箭头）+ 失败中文原因或工具名摘要（最多 4 个）+ `LuminaSwitchRow`「启用」；禁用时显示「已停用，不会出现在对话的可调用工具列表中」。进入列表时自动连接启用且未连接（Disconnected）的服务器；打开关闭开关即时保存并连接/断开。
  - **新建 / 编辑页**：顶部标题「新建服务器 / 编辑服务器」；「服务器」卡包含名称 `TextField`（计数 /40）、服务器地址 `TextField`（如 `http://192.168.1.5:3000/mcp`）、鉴权单行 `TextField`（placeholder「Authorization: Bearer xxx」，说明冒号前为请求头名、留空无鉴权、整行加密保存）；「状态」卡包含 `LuminaSwitchRow`「启用这个服务器」与 `LuminaListRow`「连接诊断」（点击用当前未保存输入测试并展示「连接成功 · 协议 · 延迟 · 服务名/版本 + 工具列表」或红色中文失败原因，如鉴权失败 / 路径 404 / 无法连接 / 超时）；**底部悬浮操作区**放在 `GlassPage.bottomBar` 插槽（不随内容滚动，`windowInsetsPadding(navigationBars ∪ ime)` 避让导航栏与输入法，列表底部预留 `InputBar + xxl` 避免最后一项被遮挡）：左侧同款 `LuminaGlassFloatingButton`「连接诊断 / 检测中…」（禁用态防重复点击），右侧主色玻璃 `LuminaGlassFloatingActionBar`「保存并连接」，两者并排且均为 Miuix `GlassFloatingToolbar` 胶囊（高级材质关闭时退回纯色胶囊；保存后由 `McpClientManager.connectAsync` 在独立作用域握手并返回列表）；编辑态 `TextButton`「删除这个服务器」→ `LuminaConfirmDialog(destructive=true)`；页尾说明第一版协议边界。
  - 所有 MCP 文案、图标、卡片均为 Miuix 原生组件与 `MiuixIcons.Link`，不新增玻璃组件或裸色值。
- `FeedbackScreen`「问题反馈」：`GlassPage(expandable=false, reserveBottomNav=false, onBack)`，分组标题内置在白色 `LuminaCard` 中，每项配 `LuminaIconTile` 彩色图标：联系我们「加入交流群」（打开 QQ 群邀请链接，QQ 频道不加入口）；反馈与建议「前往 GitHub 反馈」（打开 GitHub Issues）、「前往 Gitee 反馈」（打开 Gitee Issues）、「应用内反馈」（同页切换编辑器，顶部用 `LuminaSegmentedTabs` 等宽白色外框 + 浅灰滑动胶囊切换「Bug 反馈 / 功能建议」，点击或横向拖动时选中胶囊滑动、文字不滚动，填写可选标题与 800 字内反馈内容，提交时校验非空并打开预填类型、标题、正文、应用版本与设备信息的 GitHub Issues 新建页，版本设备说明内置在反馈卡片底部）；开发进度「查看开发进度」进入 `DevelopmentProgressScreen`。
- `DevelopmentProgressScreen`「开发进度」：`GlassPage(expandable=false, reserveBottomNav=false, onBack)` + `LazyColumn`；数据来自 `DevelopmentProgressRepository` 请求 Gitee Issues 公共 API（`huaimenga/lumina`）并本地缓存 5 分钟。顶部使用 `LuminaSegmentedTabs` 等宽白色外框 + 浅灰滑动胶囊筛选「全部 / 新功能 / Bug 修复」，点击或横向拖动时选中胶囊滑动、文字不滚动，配色与首页底部玻璃导航的白色外框 + 浅灰选中胶囊一致；列表卡片 `LuminaCard` 展示分类、日期、标题（`title4`）、摘要、主色 8% 浅底「官方回复」（仓库作者 `huaimenga` 的最新评论）与五段进度条（`ProgressStatus.step` 决定点亮相隔段数，未点亮轨道用 `onSurfaceVariantSummary` 18% 透明度）；对应状态为待确认 / 已确认 / 开发中 / 待发版 / 已发布，点击卡片用 `LocalUriHandler` 打开 Gitee Issue。首次进入自动加载，顶部显示「共 N 项」与 Miuix `TextButton`「刷新」；加载中、失败（可重试）、空 Issue 与筛选无结果统一使用轻盈的居中占位状态（圆形图标底板 + 标题 + 说明 + 轻量 `TextButton` 操作，不使用大块白卡和主色实心按钮）；刷新失败且已有缓存时在列表上方显示红字提示。所有文案经 `tr()` 并补齐英文词条。
- `AppDetailScreen`：动态极光关于页：`LuminaHeroDetailPage` + 顶部固定绘制应用图标 + 渐变字「Lumina」与版本号（列表首项使用 200dp 等高占位），随滚动按「版本号 0~40dp → Lumina 28~88dp → 应用图标 68~132dp」依次缩小并淡出（smoothstep，缩放 1→0.78/0.76/0.74，层级高于滚动卡片避免被裁切）；全屏极光在粉紫 ↔ 蓝紫之间以 6s 半周期较快变色、色团 12s 漂移，随滚动淡出为页面底色（底部为纯白 / 深灰底，底部预留 160dp 让 hero 完全滑出顶栏）；顶栏使用 Miuix 原生 `GlassTopAppBar`（`progressiveBlur`，顶部即显示圆形玻璃返回键，居中「应用详情」标题随滚动淡入，配合渐进模糊带；材质与描边按全局 `LuminaGlassSpec` 切换）。下方三张 `LuminaCard(containerAlpha = FrostedCard)` 半透明卡片：第一张为「接受测试版」开关（`LuminaSwitchRow`，默认关闭；开启后才接收 `-NNb` 测试版更新，设置在 `UpdateManager` 中持久化并触发列表重算），第二张为「项目仓库（点击弹出 `LuminaRepoSheet` 底部玻璃弹层：GitHub / Gitee + 完成）/ 用户协议（`TermsOfServiceScreen`）/ 隐私政策（红字「已同意」，进入 `PrivacyPolicyScreen`）/ 开源协议（`Apache-2.0`，进入 `OpenSourceAgreementScreen`）/ 开源许可（`第三方组件`，进入 `OpenSourceLicensesScreen`）」，第二张为可折叠「特别致谢」（Miuix / Jetpack Compose / OkHttp / Kotlin / WorkManager，默认展开，蓝字署名 + 右对齐作者）。
  - **法律文档通用文章布局**：`core/legal/LegalDocuments.kt` 定义块式 `LegalArticle(title, subtitle, metaLines, sections)`（`Paragraph / Callout / Subheading / Bullets`），`core/designsystem/component/LuminaLegalArticle.kt` 统一渲染：大标题 `title1` + 副标题 `title3` + 元信息灰字，逐节放入白色圆角 `LuminaCard`，正文为 `onSurfaceVariantSummary`，Callout 用主色 10% 浅底圆角框，Bullets 用主色圆点。`LegalDocumentScreen` 用 `GlassPage(expandable = true, reserveBottomNav = false)` 让大标题随滚动收起为居中玻璃顶栏标题；隐私政策、用户协议与开源协议均复用该文章布局。
  - **隐私政策**：`PrivacyPolicyScreen`（`LegalDocumentScreen` 薄封装）按「引言与适用范围 / 开发者信息与联系方式 / 本地保存的信息 / 联网请求与第三方服务 / 权限说明 / 你的选择与数据删除 / 未成年人保护 / 政策更新与联系我们」说明本地存储、Android Keystore AES-256-GCM 加密、API Key 与 MCP 鉴权、模型/MCP/Gitee 更新联网与系统权限，内容与实现一致；`BackHandler` 与顶栏返回回到应用详情。
  - **开源协议**：`OpenSourceAgreementScreen`（`GlassPage(expandable = true)` + `LuminaLegalArticle`）说明 Lumina 自身采用 Apache License 2.0 的开源许可：包含「开源协议摘要 / 你需要遵守什么 / 关于保证与责任」三节、Apache-2.0 与 GPL/AGPL 区别提示、可做与需遵守事项圆点列表；页尾独立卡片「查看 Apache License 2.0 许可全文」打开 `https://www.apache.org/licenses/LICENSE-2.0`，并附 Gitee 项目仓库地址。
  - **开源许可**：`OpenSourceLicensesScreen`（`GlassPage(expandable = true)` + `LazyColumn`）明确自身基 Apache-2.0 开源并引导至「开源协议」；按「界面与框架 / 网络 / 测试（不随应用分发）」分组展示各组件名称、版本与主色浅底许可徽标（Miuix / Compose / AndroidX / Kotlin & Coroutines / OkHttp / Okio 为 Apache-2.0，JUnit 4 为 EPL-1.0）；底部为许可全文卡片与 Miuix 项目地址脚注。`BackHandler` 与顶栏返回都回到应用详情。
- `LiveNotificationScreen`「实况通知」：`GlassPage(expandable=false, reserveBottomNav=false, onBack)` + `LazyColumn`，沿用 `LuminaCard` + `LuminaListRow`，自上而下：
  1. **AI 回复实况通知**卡：`LuminaSwitchRow`（标题 + 两行说明「生成回复时在状态栏、锁屏与通知抽屉显示实时进度」+ Miuix `Switch`，即时写入 `LiveNotificationController.setEnabled`）。
  2. **权限**卡：通知权限行（右侧状态「已授权 / 未授权 / 总开关已关 / 渠道已关闭」，副标题保持单行不截断：已授权「点击前往系统通知设置」、未授权「点击授权」、总开关关闭「点击前往系统设置」、渠道关闭「点击前往设置」；点击已授权直接跳系统通知设置，未授权才走 `RequestPermission(POST_NOTIFICATIONS)`，权限申请后自动刷新）、实况通知权限行（右侧状态「需 Android 16 / 待开启通知 / 已允许 / 未允许」；Android 16+ 已允许可跳 `ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`，旧版本无箭头不可点，副标题「Android X 使用标准进度通知」）。
  3. 页面底部 `GlassPage.bottomBar` 放置与「检查更新」「测试连接」同款的 `LuminaGlassFloatingButton`「开始测试 / 结束测试」（避让导航栏；未授权时先申请权限，授权成功后自动开始演示）。
  4. 页脚说明实况通知行为与 Android 16 置顶卡片 / 旧版本回退文案。
  - 权限状态在 `LifecycleEventEffect(ON_RESUME)` 刷新；系统设置跳转依次尝试目标 action → `ACTION_APP_NOTIFICATION_SETTINGS` → `ACTION_APPLICATION_DETAILS_SETTINGS` 容错。页面不直接使用任何玻璃组件或裸色值。
  - 通知样式（`LiveNotificationController`）：Android 16+ `ProgressStyle` + `setRequestPromotedOngoing(true)` 请求 Live Updates 置顶实况卡片；Android 13–15 回退标准不确定进度通知。`ProgressStyle` 通知在通知抽屉默认折叠为「标题 · 副标题 + 进度条」，展开显示正文摘要与「停止 / 结束测试」action；后台完成时收敛为普通 autoCancel 通知。

**8.4.3 主动消息 `ProactiveSettingsScreen.kt`**
- 入口：设置首页「对话体验」组 `ID_PROACTIVE`，动态值显示「已开启 / 已关闭」，搜索关键词覆盖 主动消息 / 随机 / 定时 / 通知 / proactive 等。
- `GlassPage(expandable=false, reserveBottomNav=false, onBack)` + `LazyColumn`：总开关（显示下次触发时间或已暂停）、会话选择（用户自行勾选需要开启的会话，会话卡显示未读红点）、发送频率下拉（`LuminaDropdownPopup`，不展示间隔说明）、免打扰时段（自定义开始/结束时间，Miuix `NumberPicker` 滚轮选择，支持跨天）、新消息通知开关、通知权限（区分运行时权限 / 系统总开关 / 渠道禁用，运行时权限已授予时直接跳系统设置）、省电策略、发送记录与清空记录；页面底部 `GlassPage.bottomBar` 放置与「检查更新」同款的 `LuminaGlassFloatingButton`「立即试一次」（执行中显示「执行中…」并禁用，点击后弹出「测试结果」）。
- 调度：WorkManager 链式单次任务按随机间隔触发，不调用 MCP；生成时注入角色、时间与会话记忆，成功后写入原会话并更新未读。手动测试跳过错峰间隔、免打扰与每日上限，但仍要求总开关开启且至少选择一个会话，并检查模型配置、会话生成状态与通知权限。
- 文案面向用户简洁，不出现 WorkManager、MCP 等技术术语。

**8.4.4 角色提示词 `RolePromptScreen.kt`**
- `RolePromptsScreen(backdrop, onBack)` 在同一页面内切换列表与编辑器，编辑器内用 `BackHandler` 返回列表；列表与编辑器均复用 `GlassPage(expandable=false, reserveBottomNav=false, onBack)`。
- 列表：顶部说明文案 + `LuminaCard`/`LuminaListRow` 展示角色名称、提示词单行省略与认知模式标签（`沿用我的信息` / `单独填写`）；空状态卡片含「新建提示词」按钮；右下 `LuminaGlassFab` 新建。点击条目进入编辑。
- 编辑器：`TextField` 输入名称（上限 20，计数 `N/20 · 新建对话时显示在选择列表里`）与多行角色提示词（上限 3000）；「对角色的用户认知」分组与 `LuminaSwitchRow`「沿用我的信息」：开启时展示说明「使用「我的信息」里的昵称、性别、国家/地区；不包含邮箱。修改资料后会自动生效。」及当前资料预览「将使用：昵称 · 性别 · 国家/地区」；关闭时显示多行 `TextField` 单独填写用户认知（上限 1000）；保存校验非空与字数上限，错误文案 `LuminaTokens.Tint.Red`；「保存提示词 / 保存修改」用 Miuix `Button`；编辑态页尾「删除提示词」`TextButton` → `LuminaConfirmDialog(destructive=true)` 确认删除。
- 持久化与组装：`RolePromptRepository` 存 `filesDir/lumina_role_prompts.json`；`ChatSession` 保存创建时快照（`rolePromptId / rolePromptName / rolePromptText / useProfileCognition / customCognition`）；`RolePromptPromptBuilder.buildSystemPrompt(session, profile)` 在每次请求时生成系统提示词：无角色为 Lumina 默认提示词；有角色为「固定扮演规则 +【角色设定】角色名称/提示词快照 +【关于用户】」——沿用资料实时读取当前昵称/性别/国家或地区（不含邮箱），单独填写使用会话快照中的自定义认知；修改/删除提示词不影响旧会话。

**8.4.5 个人资料持久化**
- `UserProfile(nickname="", avatarPreset=0, avatarPhotoPath=null, email="", gender="保密", country="中国")`；全新安装昵称与邮箱为空（界面显示「未设置」），常量 `DEFAULT_NICKNAME / DEFAULT_EMAIL / DEFAULT_GENDER / DEFAULT_COUNTRY`、`MAX_NICKNAME_LENGTH=16`、`MAX_EMAIL_LENGTH=64`、`PRESET_COUNT=6`、选项表 `GENDERS = [男, 女, 保密]`、`COUNTRIES = [中国, 中国香港, 中国澳门, 中国台湾, 新加坡, 马来西亚, 日本, 韩国, 美国, 英国, 其他]`。
- `UserProfileRepository` 存 `SharedPreferences("lumina_user_profile")`；`update()` 统一 trim、空值回退默认、截断长度、性别/国家不在选项表时回退默认；`MainActivity.onCreate` 在 `setContent` 前调用 `AppGraph.init(applicationContext)`。

### 8.5 首次启动引导 `feature/onboarding`

参照 Nexio 首次引导：欢迎 → 设置语言 → 协议与声明 → 基础设置 → 完成，仅全新安装首次启动显示；老用户升级与已完成用户冷启动直接进入消息页。

- **触发与持久化**：`AppGraph` 最先初始化 `OnboardingRepository`（`SharedPreferences("lumina_onboarding")`）。首次读取若不存在 `state_initialized`，检查是否已有旧应用数据（除 `lumina_onboarding.xml` 外的 `shared_prefs/*.xml`、`filesDir/lumina_chat_store.json`、非空 `filesDir/chat_images`）：有则视为老用户直接写 `completed=true`，否则写 `completed=false`，并同步 `commit()` `state_initialized=true`，保证引导中途被杀后重启仍停留在引导而非误判老用户。`LuminaApp` 收集 `completed`，未完成时在 `LuminaTheme` 内直接渲染 `OnboardingFlow` 并跳过主界面背板创建；点击「开始使用」调用 `complete()` 并触发 `updateManager.autoCheck()`（MainActivity 仅在已完成时自动检查更新）。
- **骨架与视觉**：`LuminaOnboardingScaffold` 封装采样层（不透明极光渐变底 + 蓝紫光雾缓慢漂移 + 内容 + 可选 `dimOverlay`）与玻璃层（左上圆形返回键、底部玻璃主操作胶囊、欢迎页圆形箭头）；feature 层不直接创建 backdrop 或引用 `.glass.`；深浅色两套极光色板跟随 `MiuixTheme.colorScheme.background` 明度切换。欢迎页保留同一套浅色极光，居中显示大号蓝紫粉渐变「Lumina」（深色主题用浅紫粉渐变）+ 呼吸柔光光晕 + 副标题「本地优先的 AI 对话伙伴」；950ms 动画渐显标题、收起暗幕并淡入箭头按钮；箭头为自绘普通右箭头，使用主题内容色（`MiuixIcons.Forward` 为外链样式，不用于此处）。
- **步骤**：欢迎页为浅色极光背景 + 大号蓝紫粉渐变「Lumina」品牌字 + 柔光光晕与小字副标题 + 底部圆形玻璃箭头；语言页 `MiuixIcons.Translate` + 「设置语言」+ 白卡三选项（跟随系统 / 简体中文 / English，选中主色对勾），点击即 `AppLanguage.apply()` 切换并跟随 Activity 重建，当前页与语言选中状态保持；协议页 `MiuixIcons.Notes` + 说明 + 白卡两行入口（用户协议 / 隐私政策）+ 底部可点击勾选行，未勾选时「继续」禁用，条款查看页在同一流程内以 `LegalDocument`（`core/legal/LegalDocuments.kt`）配合共享文章布局 `LuminaLegalArticle(showHeader = true)` 展示大标题、章节卡片、提示框与圆点列表，并在顶部保留 76dp 让位返回按钮；基础设置页沿用设置页的风格与开关行（自动切换深色模式 / 高级材质 / 预测性返回 / 触感反馈），直接绑定 `AppThemeState` 并实时生效；完成页居中「Lumina」+ 副标题 + 「开始使用」主胶囊。
- **返回与转场**：`AnimatedContent` 横向推入淡出；`BackHandler` 按步骤返回（条款查看 → 协议与声明 → 设置语言 → 欢迎；完成 → 基础设置）。文案全部经 `core/i18n/AppText` 支持中英双语。

---

## 9. 规范落地：`checkUiConstraints`

根 `build.gradle.kts` 注册的校验任务，`app:check` 已依赖它，也可单独运行：

```powershell
.\gradlew.bat checkUiConstraints --console=plain
```

| 规则 | 范围 | 说明 |
| --- | --- | --- |
| 禁 `androidx.compose.material3` / `material.` / `material.icons` | 全部 `.kt` | 只用 Miuix + Compose foundation/ui |
| 禁 `android.widget.Toast` / `android.app.AlertDialog` / `android.app.Dialog` / `androidx.compose.ui.window.Dialog` / `android.widget.PopupWindow` | 全部 `.kt` | 弹层一律走 Miuix 玻璃组件 |
| 禁 `Color(0x...)` | `feature/` | 颜色取 `MiuixTheme.colorScheme` |
| 禁自定义 `fontSize` / `fontWeight` | `feature/` | 统一使用 `MiuixTheme.textStyles`，高亮用主色或浅底 |
| 禁 `rememberLayerBackdrop` / `layerBackdrop(` | `feature/`（`feature/home/` 豁免） | 背板只能由外壳创建、由 `GlassPage` 录制 |
| 禁 `.glass.`（import 或调用） | `core/designsystem/` 之外 | 玻璃组件只能经 designsystem 封装使用 |
| 禁 Compose Material 依赖 | `app/build.gradle.kts` | 只用 Miuix + Compose foundation/ui |

检查前会剔除注释内容，避免注释中的关键词造成误报。

---

## 10. 新增页面 / 组件检查清单

- [ ] 页面用 `GlassPage`，背板由 `LuminaApp` 创建并在切页时换用「当前页的背板」。
- [ ] 页面里没有任何 `.glass.` import；需要新玻璃形态时先在 `core/designsystem/component` 加封装。
- [ ] 内容区没有玻璃组件；卡片用 `LuminaCard`。
- [ ] 颜色全部取自 `MiuixTheme.colorScheme`；尺寸 / 圆角 / 时长取 `LuminaTokens`。
- [ ] 图标来自 `MiuixIcons`。
- [ ] 对话框用 `LuminaConfirmDialog`（保持常驻组合，由 `show` 控制）。
- [ ] 运行 `./gradlew checkUiConstraints` 通过。

---

## 11. 预览

模拟器实拍（`velune_test` API 35 为 1080×2400；实况通知实测含 `lumina_live36` API 36 的 720×1600），位于 `docs/`：

| 文件 | 内容 |
| --- | --- |
| `preview-messages.png` | 消息页（浅色，HyperOS 新配色） |
| `preview-settings.png` | 设置首页（搜索框 + 资料卡 + 彩色图标分组） |
| `preview-search.png` | 设置搜索态：顶部形变搜索框 + 圆形关闭钮、搜索记录流式胶囊、自动弹起软键盘（底部导航隐藏） |
| `preview-search-result.png` | 设置搜索结果：点击「深色模式」历史词命中「主题模式」 |
| `preview-profile.png` | 我的信息页（HyperOS 结构：基础资料 / 详细资料卡片，Miuix BasicComponent 行） |
| `preview-profile-avatar.png` | 头像选择弹窗（6 预设 + 从相册选择 / 恢复默认） |
| `preview-profile-gender.png` | 性别单选弹窗（Miuix RadioButton） |
| `preview-profile-email.png` | 邮箱编辑弹窗（Miuix TextField + GlassDialogButton） |
| `preview-profile-country.png` | 国家或地区单选弹窗（可滚动） |
| `preview-personalization.png` | 应用个性化（浅色，主题双预览卡 + 高级材质 + 材质风格 + 动态取色） |
| `preview-personalization-dark.png` | 应用个性化（深色，深色模式选中） |
| `preview-chatsettings.png` | 对话与模型：服务商 / API 地址 / API Key（密文状态）/ 模型 / 测试连接 / 分段回复开关 / 消息存储 |
| `preview-appdetail.png` | 应用详情顶部：常驻流动极光背景 + 渐变 `Lumina` 品牌字 + 项目仓库 / 用户协议 / 隐私政策（红字「已同意」）/ 开源协议 / 开源许可 / 参数卡（浅色） |
| `preview-appdetail-mid.png` | 应用详情中间滚动：大字原位渐隐、居中标题淡入、玻璃顶栏渐变带与背景模糊开始出现、极光背景保持可见（浅色） |
| `preview-appdetail-scrolled.png` | 应用详情滚到底部：极光背景仍持续流动、圆形玻璃返回键 + 居中标题 + 模糊玻璃顶栏、半透明卡片 + 特别致谢 |
| `preview-appdetail-dark.png` | 应用详情深色顶部：深紫 / 蓝 / 玫红动画极光 + 浅色渐变品牌字 + 深灰卡片 |
| `preview-repo-sheet.png` | 应用详情点击项目仓库：底部玻璃弹层「项目仓库」+ GitHub / Gitee 圆形图标 + 全宽「完成」按钮 |
| `preview-chat.png` | 会话页（浅色，用户主色气泡 + AI 分段白色气泡 + Markdown/代码块 + 顶栏渐变遮罩 + 玻璃输入栏） |
| `preview-roleprompts-settings.png` | 设置首页新增「角色提示词」入口（橙色 Create 图标，显示已保存数量 `1 个`） |
| `preview-roleprompts-list.png` | 角色提示词列表（名称 + 提示词预览 + 认知模式标签「单独填写」） |
| `preview-roleprompts-editor.png` | 角色提示词编辑页（名称 / 多行角色提示词 / 沿用我的信息开关 OFF + 自定义用户认知） |
| `preview-roleprompts-messages.png` | 消息页角色会话卡（预览上方主色标签「角色 · DeskMate」） |
| `preview-roleprompts-newdialog.png` | 新建对话弹窗（单选普通对话 / DeskMate，底部取消、开始对话） |
| `preview-roleprompts-chat.png` | 角色会话页（顶栏副标题「DeskMate · 硅基流动 · mock-model」，输入栏 placeholder「给 DeskMate 发消息…」） |
| `preview-roleprompts-delete.png` | 删除角色提示词确认框（提示已创建会话不受影响） |
| `preview-dropdown-provider.png` | 模型服务：服务商行锚定式玻璃下拉菜单（DeepSeek / 硅基流动 / 小米 MiMo / 自定义，选中项主色文字 + 对勾） |
| `preview-dropdown-material.png` | 应用个性化：材质风格行锚定式玻璃下拉菜单（柔光玻璃 / 轻柔透砂，带材质说明） |
| `preview-fab-softglass.png` | 消息页「柔光玻璃」材质下的新建对话玻璃 FAB（主色层 55%，透出背景模糊） |
| `preview-fab-softfrost.png` | 消息页「轻柔透砂」材质下的新建对话玻璃 FAB（主色层 72%，磨砂感更重） |
| `preview-live-settings.png` | 实况通知设置页（Android 16 模拟器：AI 回复实况开关、通知权限已授权、实况通知权限已允许、测试实况通知） |
| `preview-live-update.png` | Android 16 原生 Live Updates：后台流式生成时通知抽屉置顶的实况卡片（「Lumina · AI 回复 · mock-slow」、正文尾段、不确定进度条、「停止」action） |
| `preview-live-complete.png` | 后台生成完成后的普通收敛通知（「Lumina · 回复完成」、会话标题、末段摘要、autoCancel） |
| `preview-live-legacy.png` | Android 15 回退：标准不确定进度通知（静音分组卡片，标题「Lumina 实况通知 · 实况通知测试」+ 进度条；展开后可见正文与结束测试 action） |