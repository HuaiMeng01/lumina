# Lumina

基于 **Miuix 0.9.5-beta03** 与 **OS4 玻璃材质（miuix-glass）** 的 Android AI 聊天应用。已接入 OpenAI 兼容协议（内置 DeepSeek / 硅基流动 / 小米 MiMo / 自定义网关），API Key 通过 Android Keystore AES-256-GCM 密文保存，支持流式回复、测试连接、微信式分段逐条发送、失败自动重试（最多 5 次，Miuix Snackbar 轻提示重试状态）、停止生成、本地会话持久化与**发送照片**（OpenAI 多模态 `image_url`，相册选图后压缩存本机）。模型服务拆分为「主模型」与「视图模型（识图）」：可沿用主模型，也可单独指定支持图片输入的模型，含图片上下文时自动切换；设置分为「模型服务」（服务商 / 地址 / Key / 主模型 / 获取模型 / 视图模型 / 测试连接）、「对话设置」（分段回复 / 回车发送 / 时间感知 / 消息存储）、**「角色提示词」**（角色扮演：名称、角色提示词、对角色的用户认知可沿用「我的信息」的昵称/性别/国家或单独填写；新建对话时选择普通对话或已保存角色，会话保存创建时快照，修改/删除提示词不影响旧会话）与**「实况通知」**（AI 生成回复时自动发布原生进度通知：Android 16+ 请求系统置顶为 Live Updates 实况卡片，Android 13–15 回退为标准不确定进度通知；支持停止生成、后台完成通知与点击直达会话）；**模型服务商与材质风格**使用 Miuix `GlassDropdownPopup` 锚定式玻璃下拉菜单（选项主文案 + 副说明，选中项主色文字 + 对勾）。**MCP 工具调用**：支持添加多个远程 MCP 服务器（安卓可用的 Streamable HTTP，IP/域名 + 端口 + 路径，兼容 JSON / SSE 响应，允许局域网明文 `http://`），鉴权请求头整行 AES 加密保存；对话中模型可按需调用已启用服务器的工具，聊天页在 AI 气泡内以可展开的工具卡片展示调用中 / 成功 / 失败、参数与返回结果。

- 中英双语：支持跟随系统 / 简体中文 / English 应用内切换（Android 13+ per-app language），界面、通知、错误提示与 AI 回复语言策略同步适配；桌面长按应用提供「新建对话 / 继续最近对话 / 模型服务」快捷方式。
- 应用个性化：外观 / 材质与色彩 / 交互三个分区；支持**自动切换深色模式**（跟随系统深浅色）、**预测性返回**（系统边缘返回手势跟手预览上一页，松手完成、取消回弹）与**触感反馈**（点击、开关切换、底部导航滑动刻度、长按）；所有个性化选项经 `AppearanceRepository` 持久化到 SharedPreferences `lumina_appearance`，重启后保持。
- MCP 工具调用：设置首页新增「MCP 服务」，支持多服务器管理、连接诊断、启用开关与「保存并连接」；对话最多连续 5 轮工具调用，系统提示词注入工具清单，工具结果实时回传模型继续作答；聊天页在 AI 气泡内展示可展开的工具调用卡片，并随消息持久化。
- 主动消息：在「设置 › 主动消息」中开启后，按随机间隔向选中的会话发送消息（不调用 MCP）；支持独立通知渠道、未读红点、免打扰时段、每日上限、立即试一次、发送记录与清空记录。
- 应用更新：打开应用时静默检查 Gitee Release 最新版本，也可在「设置 › 更新」手动检查；更新页展示版本概览卡与历史版本列表，顶部版本卡翻面查看当前版本日志，历史版本卡翻面查看全部日志并定位到该版本，支持应用内下载 APK 并交由系统安装，下载时底部玻璃「检查更新」按钮内以左→右的双层水波填充显示进度；Gitee API 限流或异常时自动改用发布页 HTML 解析，并在本地缓存最近一次更新日志；`-NNb` 后缀为测试版，默认只接收正式版，在「应用详情 › 接受测试版」开启后才接收测试版，历史版本卡片在版本号前显示「测试版 / 正式版」徽标，正式版更新日志会汇总前置测试版内容。
- 新手引导：全新安装首次启动依次展示欢迎、设置语言、协议与声明、基础设置、完成五步；保留浅色极光背景，欢迎页展示蓝紫粉渐变「Lumina」品牌字、呼吸柔光与副标题「本地优先的 AI 对话伙伴」，全程使用 Miuix 原生玻璃返回键 / 主操作胶囊；语言可选跟随系统 / 简体中文 / English，协议页可查看内置《Lumina 用户协议》与《Lumina 隐私政策》；老用户升级或已完成引导后冷启动直接进入消息页。
- 包名：`com.lumina.chat`（debug 后缀 `.debug`）
- 最低系统：Android 13（API 33，`miuix-blur` 的 AGSL 渐进模糊依赖 API 33 `RuntimeShader`）
- 目标系统：API 35，编译 SDK 37.2
- 实况通知：Android 16（API 36）原生 Live Updates（`POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`），Android 13–15 自动回退为标准进度通知
- 单模块 `:app` 工程

---

## 1. 快速开始

```bash
./gradlew :app:assembleDebug --console=plain   # 构建 debug APK
./gradlew checkUiConstraints --console=plain   # UI 规范校验
./gradlew check --console=plain                # 含 checkUiConstraints
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.lumina.chat.debug/com.lumina.chat.MainActivity
```

---

## 2. 技术栈

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| AGP | 9.5.2 | Compose 1.13 要求 ≥ 9.1 |
| Kotlin | 2.4.21 | 与 miuix 0.9.5 的 stdlib 对齐 |
| Compose BOM | 2026.11.01 | foundation / ui / ui-graphics；**不引 material2/3** |
| Miuix | 0.9.5-beta03 | `miuix-ui-android`、`miuix-glass-android`、`miuix-icons-android` |
| core-ktx | 1.18.0 | |
| activity-compose | 1.13.0 | `enableEdgeToEdge`、`BackHandler` |
| lifecycle-runtime-compose | 2.9.1 | |
| coroutines-android | 1.10.2 | |
| WorkManager | 2.10.1 | 主动消息后台随机调度（链式单次任务） |
| OkHttp | 4.12.0 | OpenAI 兼容 SSE 流式请求与取消 |
| JUnit | 4.13.2 | `ReplySegmenter` 分段器单元测试 |

`gradle.properties` 关键开关：`android.builtInKotlin=false`、`android.newDsl=false`（AGP 9.5 下使用 `org.jetbrains.kotlin.android` 插件）。

---

## 3. 目录结构

```
app/src/main/java/com/lumina/chat/
├── MainActivity.kt                     # 唯一 Activity：enableEdgeToEdge + setContent { LuminaApp() }
│
├── core/
│   ├── designsystem/                   # 唯一允许接触 Miuix 玻璃组件的地方
│   │   ├── token/LuminaTokens.kt       # 间距 / 圆角 / 尺寸 / 动效 / 透明度令牌
│   │   ├── theme/LuminaTheme.kt        # AppThemeState、ThemeMode、LuminaTheme、LocalAppThemeState（自动深色 / 触感注入）
│   │   ├── theme/AppearanceSettings.kt # 外观与交互设置数据类（持久化快照）
│   │   ├── theme/LuminaMaterial.kt     # MaterialStyle、LuminaGlassSpec、LocalLuminaGlassSpec、buildLuminaGlassSpec
│   │   ├── feedback/LuminaHaptics.kt   # 触感反馈接口 + ViewLuminaHaptics + LocalLuminaHaptics
│   │   ├── wallpaper/AmbientWallpaper.kt # 不透明柔光壁纸（玻璃采样源）
│   │   └── component/
│   │       ├── GlassPage.kt            # GlassPage + 玻璃封装（IconButton/FAB/Container/NavBar/Dialog）
│   │       ├── LuminaFloatingActionBar.kt # 底部悬浮玻璃主操作条（Miuix GlassFloatingToolbar + Button）
│   │       ├── LuminaThemePreview.kt   # 浅色 / 深色主题预览卡（选中主色描边）
│   │       ├── LuminaHeroDetail.kt     # 动态极光详情页骨架（随滚动淡出为页面底色）+ Miuix 原生玻璃顶栏 + 渐变品牌字（应用详情）
│   │       ├── LuminaRepoSheet.kt      # 项目仓库底部玻璃选择弹层（GitHub / Gitee + 完成）
│   │       ├── LuminaCard.kt           # 内容卡片（非玻璃）
│   │       ├── LuminaGlassInputBar.kt  # 聊天输入栏
│   │       ├── LuminaAvatar.kt         # 头像（相册照片 / emoji 渐变预设）
│   │       ├── LuminaListRow.kt        # 设置列表行（可点击走 Miuix BasicComponent）+ LuminaSwitchRow + LuminaIconTile
│   │       ├── LuminaDropdown.kt       # Miuix 锚定式玻璃下拉菜单（GlassDropdownPopup + GlassPopupItem 封装）
│   │       ├── LuminaMarkdown.kt      # 轻量 Markdown 渲染（标题/列表/引用/代码块复制/行内样式/链接）
│   │       ├── LuminaSearchField.kt    # 设置搜索激活态输入框（Miuix TextFieldState API）
│   │       ├── LuminaGlassSearchField.kt # 设置页固定玻璃搜索栏（GlassTextField + glassPanel）
│   │       ├── LuminaOnboardingScaffold.kt # 首次引导骨架：极光采样层 + 玻璃返回键 / 主操作胶囊 / 圆形箭头
│   ├── navigation/AppTab.kt            # 一级入口枚举：Messages("消息")、Settings("设置")
│   ├── legal/LegalDocuments.kt         # 内置《Lumina 用户协议》《Lumina 隐私政策》与 Apache-2.0 开源协议（块式正文，引导与设置内查看共用）
│   └── util/TimeFormat.kt              # 会话时间 / 消息时间格式化
│
├── data/
│   ├── model/ChatModels.kt             # MessageRole / MessageStatus / ChatMessage / ChatSession / MAX_REPLY_RETRIES
│   ├── model/UserProfile.kt            # 用户资料（昵称、头像预设 / 相册路径）
│   ├── model/ProactiveModels.kt        # 主动消息设置、频率枚举与发送记录模型
│   ├── ChatRepository.kt               # 仓库接口（StateFlow，含 storageError）
│   ├── FileChatRepository.kt           # JSON 文件持久化（原子替换；损坏文件备份为 .corrupt 不覆盖；写盘失败通过 storageError 提示）
│   ├── RolePromptRepository.kt         # 角色提示词持久化（filesDir/lumina_role_prompts.json）
│   ├── RolePromptPromptBuilder.kt      # 角色提示词 + 用户认知 → 系统提示词组装（纯 Kotlin）
│   ├── SecretCipher.kt                 # AndroidKeyStore AES-256-GCM 加解密
│   ├── mcp/
│   │   ├── McpModels.kt                # 服务器配置 / 工具 / 连接状态 / 地址与鉴权校验 / 工具名清洗
│   │   ├── McpHttpClient.kt            # Streamable HTTP JSON-RPC：initialize / SSE 兼容 / tools list & call / 会话头
│   │   ├── McpToolCodec.kt             # MCP 工具 → OpenAI function tools 定义与暴露名映射
│   │   ├── McpServerRepository.kt      # MCP 服务器持久化（filesDir/lumina_mcp_servers.json，鉴权密文）
│   │   └── McpClientManager.kt         # 连接池 / 工具缓存 / 状态流 / 自动重连与错误文本
│   ├── AiSettingsRepository.kt         # 服务商配置（各服务商独立 baseUrl/model/密文 Key）+ 分段开关 + 回车发送 + 时间感知
│   ├── AiService.kt                    # OpenAI 兼容服务：SSE 流式 / 测试连接 / 获取模型列表 / 中文错误映射
│   ├── ChatContextAssembler.kt          # 上下文合并与裁剪纯函数（合并分段回复、按完整用户回合裁剪）
│   ├── MessageSearch.kt                 # 会话内消息搜索纯函数（忽略大小写、摘要片段与高亮范围）
│   ├── SessionMemoryEngine.kt           # 单会话长期记忆纯规则（较早对话增量压缩、记忆提示词、模型输出解析）
│   ├── ChatEngine.kt                   # 应用级生成引擎：发送 / 自动重试 / 停止 / 上下文裁剪 / 后台记忆压缩 / 主模型与视图模型路由
│   ├── ReplySegmenter.kt               # 流式文本分段器（微信式多条消息，代码块不拆）
│   ├── LiveNotificationController.kt   # 实况通知控制器：监听生成流、发布/更新/收敛通知、权限与测试
│   ├── LiveNotificationFormatter.kt    # 实况通知文案纯函数（进度摘要 / 等待提示 / 重试文案）
│   ├── LiveNotificationActionReceiver.kt # 通知 action 广播：停止生成 / 结束测试
│   ├── AppearanceRepository.kt         # 外观与交互设置持久化（SharedPreferences lumina_appearance）
│   ├── UserProfileRepository.kt        # SharedPreferences 持久化
│   ├── OnboardingRepository.kt         # 首次引导状态（SharedPreferences lumina_onboarding；区分全新安装与老用户升级）
│   ├── SearchHistoryRepository.kt      # 设置搜索历史（SharedPreferences + StateFlow）
│   ├── proactive/                      # 主动消息：ProactivePlanner / Scheduler / Runner / Worker / Notifier / MessageRepository
│   └── AppGraph.kt                     # 手动 DI 装配（需先 init(context)）
│
└── feature/
    ├── home/LuminaApp.kt               # 应用外壳：主题、系统栏、背板、Tab 切换、返回栈
    ├── messages/MessagesScreen.kt      # 消息页
    ├── onboarding/OnboardingFlow.kt    # 首次引导流程：欢迎 / 设置语言 / 协议与声明 / 基础设置 / 完成
    ├── chat/ChatScreen.kt              # 会话页
    ├── update/
    │   ├── UpdateScreen.kt             # 更新页：版本卡 + 历史版本列表 + 竖向卡片翻面日志 + 玻璃「检查更新」按钮
    │   └── UpdateDialogHost.kt         # 全局更新弹窗宿主（下载进度 / 安装）
    └── settings/
        ├── SettingsCatalog.kt          # 设置项单一数据源（注册表 + 搜索）
        ├── SettingsScreen.kt           # 设置首页：搜索 + 资料卡 + 分组入口
        ├── ProfileScreen.kt            # 我的信息（头像 / 昵称 / 邮箱 / 性别 / 国家）
        ├── PersonalizationScreen.kt    # 应用个性化（外观 / 材质与色彩 / 交互：自动深色、预测性返回、触感反馈）
        ├── ModelServiceScreen.kt       # 模型服务（服务商 / API / 主模型 / 获取模型 / 视图模型 + 底部悬浮测试连接）
        ├── McpServersScreen.kt         # MCP 服务：服务器列表 + 新建/编辑（地址、鉴权、启用、连接诊断）
        ├── ChatSettingsScreen.kt       # 对话设置（分段回复 / 回车发送 / 时间感知 / 消息存储）
        ├── LiveNotificationScreen.kt   # 实况通知（开关 / 权限 / 底部悬浮演示测试）
        ├── ProactiveSettingsScreen.kt  # 主动消息（总开关 / 会话选择 / 频率 / 免打扰 / 通知 / 测试 / 记录）
        ├── RolePromptScreen.kt         # 角色提示词：列表 + 编辑器（名称 / 提示词 / 用户认知）
        ├── LegalDocumentScreen.kt      # 法律文档阅读页（GlassPage 大标题折叠 + 共享文章布局）
        ├── TermsOfServiceScreen.kt     # 用户协议（应用详情子页）
        ├── PrivacyPolicyScreen.kt      # 隐私政策（应用详情子页：本地存储、加密、联网与权限说明）
        ├── OpenSourceAgreementScreen.kt # 开源协议（应用详情子页：Lumina 自身 Apache-2.0 说明 + 许可全文入口）
        ├── OpenSourceLicensesScreen.kt # 开源许可（应用详情子页：分组第三方组件与许可徽标）
        ├── AppDetailScreen.kt          # 应用详情（动态极光随滚动过渡到页面底色 + 图标/品牌字/版本 + 半透明信息卡与特别致谢）
        ├── FeedbackScreen.kt           # 问题反馈（交流群 / GitHub & Gitee 反馈 / 应用内反馈编辑器 / 开发进度入口）
        ├── DevelopmentProgressScreen.kt # 开发进度（Gitee Issues 进度卡片 / 分类筛选 / 官方回复 / 空状态与刷新）
```

依赖方向：`feature → core / data`，`data → data.model`，`core → 无业务依赖`。**feature 之间不互相引用**。

---

## 4. 架构说明

### 4.1 导航：单 Activity + 状态驱动，不引 navigation-compose

```
LuminaApp
├── selectedTab: Int             (rememberSaveable, AppTab.ordinal)
├── openSessionId: String?       (rememberSaveable)
├── settingsPageName: String     (rememberSaveable, SettingsPage.name，默认 Main)
└── 渲染优先级：
      1) openSessionId != null            → ChatScreen（独立 chatBackdrop）
      2) Settings Tab + 非 Main 的二级页   → Profile / Personalization / ModelService / RolePrompts / Chat / AppDetail
                                              （共用 settingsSubBackdrop，隐藏底部导航）
      3) 其他                              → AnimatedContent(selectedTab)
                                              ├── MessagesScreen(messagesBackdrop)
                                              └── SettingsScreen(settingsBackdrop)
                                             + LuminaBottomBar(当前 Tab 背板)
```

- 底部导航只有两项：`AppTab.Messages`（消息）/ `AppTab.Settings`（设置）；重新点「设置」会把设置子页重置回首页。
- 首次启动：`AppGraph` 最先创建 `OnboardingRepository`。全新安装且磁盘没有任何旧应用数据时视为未完成引导，`LuminaApp` 在 `LuminaTheme` 内直接渲染 `OnboardingFlow`（不创建主界面背板），完成后写入 `lumina_onboarding` 并触发静默检查更新；检测到旧 `shared_prefs`、`lumina_chat_store.json` 或非空 `chat_images` 目录则直接标记已完成，老用户升级不被打扰；首次即同步写入 `state_initialized`，引导中途被杀后仍停留在引导而不会误判为老用户。
- 设置二级页由 `SettingsPage` 枚举驱动（`Main / Profile / Personalization / ModelService / McpServers / RolePrompts / Chat / Proactive / LiveNotification / AppDetail`），返回逐级进行：会话页 → 消息页；设置二级页 → 设置首页；设置首页 → 消息页。
- **预测性返回**（AndroidManifest `enableOnBackInvokedCallback="true"`）：开启「应用个性化 › 预测性返回」后，`LuminaApp` 通过 `PredictiveBackHandler` 接管可返回状态，手势进度驱动当前页右移 28% + 缩放到 0.96 + 圆角裁切，底层渲染上一页预览（Chat→消息 Tab、设置二级页→设置 Tab、设置 Tab→消息 Tab），松手完成调用 `navigateBack()`，取消则 200ms 回弹；关闭开关或设置搜索态时退回普通 `BackHandler`。底部导航在预览期间按目标 Tab 高亮。
- **触感反馈**：`LuminaHaptics` 封装点击 / 切换 / 底栏滑动刻度 / 长按四类系统触感（`View.performHapticFeedback`），由 `LocalLuminaHaptics` 注入，`ViewLuminaHaptics` 读取 `themeState.hapticFeedback` 动态开关；已接入玻璃按钮 / FAB / 列表行 / 开关行 / 卡片 / 下拉 / 弹窗 / 聊天长按复制 / 底栏点击与横向滑动切换。
- 全屏 `AnimatedContent` 按目的地 `key` 统一驱动转场：一级 Tab 切换为带方向的轻微横移 + 淡入 + `scaleIn(0.988)`；进入二级页从右侧 22% 柔和推入并带旧页左移视差；返回时反向滑出 + 下层页面回位；底部导航 `AnimatedVisibility` 随二级页 / 搜索态淡入淡出并轻微上下位移；时长与曲线取 `LuminaTokens.Motion` + `FastOutSlowInEasing`。
- 页面切换时必须用「当前页的背板」给底部导航，否则玻璃会采到上一页的画面。

### 4.2 玻璃背板（Backdrop）

- 每个页面一块独立 `LayerBackdrop`（外壳 `rememberLayerBackdrop()` 创建）。
- `GlassPage` 把 `AmbientWallpaper + content` 录进背板，玻璃组件浮在其上采样。
- 全局玻璃配置由 `LuminaTheme` 根据「主题深浅 + 高级材质 + 材质风格」生成 `LuminaGlassSpec`，经 `LocalLuminaGlassSpec` 下发；`GlassPage` / `LuminaDialogs` / `LuminaDropdown` 中的所有 Miuix 玻璃组件统一透传 `style / material / stroke`。**模型服务商与材质风格**使用 `LuminaDropdownPopup`（`miuix-glass` 的 `GlassDropdownPopup` + `GlassPopupItem` + `rememberGlassPopupAnchor`），`GlassPage` 新增 `overlay` 槽位把弹层放在所有玻璃层之上、避免被列表裁剪；弹窗锚定在对应设置行附近，选中项主色文字 + 对勾。**高级材质关闭**时所有玻璃组件 `backdrop = null`（退化纯色 fallback），壁纸也退化为纯色底；**材质风格**在「柔光玻璃（PuredThinGlass + 中号折射样式）」与「轻柔透砂（40dp 磨砂材质 + 低折射高模糊样式）」之间切换，即时作用于顶栏、底部导航、FAB、图标按钮、输入栏、弹窗与下拉菜单。
- 详细的玻璃分层、材质与禁止项见 **[`docs/UI_SPEC.md`](docs/UI_SPEC.md)**。

### 4.3 数据层

```kotlin
interface ChatRepository {
    val sessions: StateFlow<List<ChatSession>>                          // updatedAt 倒序
    val messagesBySession: StateFlow<Map<String, List<ChatMessage>>>    // sessionId → 按时间正序
    val storageError: StateFlow<String?>                                // 本地存储异常提示；界面展示后 clearStorageError()
    fun clearStorageError()
    fun createSession(title: String, rolePrompt: RolePrompt? = null): ChatSession
    fun renameSession(sessionId: String, title: String)
    fun deleteSession(sessionId: String)
    fun clearMessages(sessionId: String)
    suspend fun appendMessage(sessionId: String, role: MessageRole, content: String, …): ChatMessage
    suspend fun updateMessage(sessionId: String, messageId: String, transform: (ChatMessage) -> ChatMessage)
    suspend fun deleteMessages(sessionId: String, predicate: (ChatMessage) -> Boolean)
}

interface AiService {
    fun streamChat(
        config: AiConfig,
        systemPrompt: String,
        turns: List<AiTurn>,
        tools: List<AiToolDefinition> = emptyList(),
    ): Flow<AiStreamEvent>
    suspend fun testConnection(config: AiConfig): ConnectionTestResult
}
```

- 当前实现：`FileChatRepository`（JSON 原子写 `filesDir/lumina_chat_store.json`，临时文件 `Files.move(ATOMIC_MOVE)` 替换；读取失败时把原文件备份为 `.corrupt-<时间戳>` 再以空数据启动，不静默覆盖；写盘失败通过 `storageError` 提示；首次启动为空会话、不预置示例对话，旧版本遗留的 `seed-lumina` / `seed-design` / `seed-travel` 种子会话读取时自动清除；流式增量仅更新内存、终态落盘；重启时把遗留 `STREAMING` 恢复为 `STOPPED` 或 `FAILED`）+ `OpenAiCompatibleService`（OkHttp SSE）。
- 服务商各自独立保存 `baseUrl / model / 密文 apiKey`，切换服务商自动恢复：DeepSeek 默认 `https://api.deepseek.com/v1` + `deepseek-chat`；硅基流动默认 `https://api.siliconflow.cn/v1` + `deepseek-ai/DeepSeek-V3`；小米 MiMo 默认 `https://api.xiaomimimo.com/v1` + `mimo-v2.6-flash`（请求显式关闭 `thinking`，避免思维链流式输出造成气泡长时间空白；测试连接使用 `max_completion_tokens`）；自定义默认空。默认 API Key 由 `SecretCipher` 经 Android Keystore（`AES/GCM/NoPadding`，别名 `lumina_ai_api_key_v1`）加密，SharedPreferences 仅存 IV+密文 Base64，界面只显示「已加密保存 ····尾 4 位」。
- `RolePrompt(id, name, prompt, useProfileCognition = true, customCognition = "", createdAt, updatedAt)`：名称 20 字 / 提示词 3000 字 / 用户认知 1000 字上限；`RolePromptRepository` 存 `filesDir/lumina_role_prompts.json`（临时文件原子替换，按 `createdAt` 倒序）。`ChatSession` 保存创建时的 `rolePromptId / rolePromptName / rolePromptText / useProfileCognition / customCognition` 快照；`RolePromptPromptBuilder.buildSystemPrompt(session, profile)` 无角色提示词时返回 Lumina 默认系统提示词，有角色时拼「固定扮演规则 +【角色设定】角色名称与提示词快照 +【关于用户】」——沿用资料模式每次请求实时读取当前昵称/性别/国家/地区（不包含邮箱），单独填写模式使用会话快照里的自定义认知；修改或删除提示词不影响旧会话。旧会话 JSON 无相关字段时按普通对话兼容加载。
- 首条用户消息会把会话标题改为消息首行前 16 个字符，并同步更新预览与 `updatedAt`。
- `AppGraph` 是唯一的依赖装配点：

```kotlin
object AppGraph {
    @Synchronized fun init(context: Context)   // MainActivity.onCreate 最先调用
    val profileRepository: UserProfileRepository
    val rolePromptRepository: RolePromptRepository by lazy { RolePromptRepository(appContext) }
    val chatRepository: ChatRepository by lazy { FileChatRepository(appContext) }
    val aiSettingsRepository: AiSettingsRepository by lazy { AiSettingsRepository(appContext) }
    val aiService: AiService by lazy { OpenAiCompatibleService() }
    val chatEngine: ChatEngine by lazy {
        ChatEngine(chatRepository, aiSettingsRepository, aiService, profileRepository)
    }
}
```

- `UserProfile`：全新安装昵称与邮箱默认为空（界面显示「未设置」，不预填任何个人信息），昵称 16 字上限；头像（6 个 emoji 渐变预设或相册图片 `avatarPhotoPath`，相册图压缩拷贝到 `filesDir/avatars/`）；邮箱通过 `isValidEmail` / `emailError` 做格式校验，编辑弹窗非法时提示「邮箱格式不正确」或「请输入邮箱」并阻止保存；性别（男 / 女 / 保密）、国家或地区（默认 中国，11 项可选）。
- `UserProfileRepository` 暴露 `StateFlow<UserProfile>`，`update()` 自动 trim、空值回退默认、长度截断、性别/国家校验回退；邮箱仅接受合法格式，非法输入保留当前有效邮箱（无有效值时回退默认）；`reset()` 恢复默认。
- 「我的信息」页按 HyperOS 版式分为**基础资料**（头像、昵称）与**详细资料**（邮箱、性别、国家或地区）两张卡片；行使用 Miuix `BasicComponent`，选项弹窗使用 Miuix `GlassDialog` + `TextField` / `RadioButton` / `BasicComponent`（封装在 `LuminaDialogs.kt`），改动即时保存。
- 设置通用组件统一 Miuix 原生交互：可点击 `LuminaListRow` 与开关行 `LuminaSwitchRow` 基于 Miuix `BasicComponent`（整行按压反馈），各设置页开关、搜索关闭 / 清除 / 历史胶囊 / 搜索结果、搜索框清除按钮、头像预设选择均改用 Miuix `IconButton` / `TextButton` / `BasicComponent` / `Card`；emoji 头像文字改用 Miuix `Text`。聊天气泡、三点动画、Markdown 代码块、主题预览卡、极光头部与渐变品牌字等 Miuix 无对应组件的区域保留自绘。
- 应用详情页改为动态极光关于页：顶部居中应用图标、渐变「Lumina」品牌字与版本号；全屏极光在「粉紫暖色 ↔ 蓝紫冷色」两套色板间以 6s 半周期较快渐变并让色团以 12s 半周期漂移；上滑时极光淡出为页面底色，滑到底部为纯白 / 深灰底（底部预留 160dp 让 hero 完全滑出顶栏）。顶栏完全使用 Miuix 原生 `GlassTopAppBar`（开启 `progressiveBlur`）：顶部即显示圆形玻璃返回键，滚动后居中「应用详情」标题与渐进模糊带淡入，材质与描边按全局 `LuminaGlassSpec` 透传（柔光玻璃与轻柔透砂在顶栏按钮 / 模糊带上可区分）。半透明信息卡展示项目仓库（底部玻璃选择弹层：GitHub / Gitee + 完成）、用户协议、隐私政策（红字「已同意」）、开源协议（Lumina 自身 Apache-2.0 说明）、开源许可（第三方组件清单）；「特别致谢」卡片默认展开，支持点击收起/展开。法律文档统一采用文章式布局：`LuminaLegalArticle` 渲染大标题 / 副标题 / 元信息与逐节白色圆角卡片，段落用正文灰字，重点提示用主色浅底圆角框，列表用主色圆点；`GlassPage(expandable = true)` 让大标题随滚动收起为玻璃顶栏。
- **问题反馈**：设置首页新增「问题反馈」入口（`SettingsCatalog.ID_FEEDBACK` → `FeedbackScreen`）：三张白色卡片内置「联系我们 / 反馈与建议 / 开发进度」分组标题，每项配彩色 `LuminaIconTile`：展示「加入交流群」（打开 QQ 群邀请链接）、「前往 GitHub 反馈」（打开 GitHub Issues）、「前往 Gitee 反馈」（打开 Gitee Issues）与「应用内反馈」（页内顶部用 `LuminaSegmentedTabs` 等宽白色外框 + 浅灰滑动胶囊切换 Bug 反馈 / 功能建议，点击或横向拖动时滑动选中胶囊、文字不滚动，填写标题与反馈内容后，携带反馈类型、应用版本、设备型号与 Android 版本信息，经预填标题/正文的 GitHub Issues 新建页提交）；QQ 频道不加入口。下方「开发进度」进入 `DevelopmentProgressScreen`，由 `DevelopmentProgressRepository` 请求 Gitee Issues 公共 API（`GET /api/v5/repos/huaimenga/lumina/issues?state=all&per_page=30`），本地缓存 5 分钟并在失败时保留上次结果：顶部用 `LuminaSegmentedTabs` 滑动胶囊按「全部 / 新功能 / Bug 修复」筛选，卡片展示分类、日期、标题、摘要、官方回复（仓库作者 `huaimenga` 在该 Issue 下的最新评论）与五段状态进度条，点击卡片打开对应 Gitee Issue；加载中、失败、无 Issue 与筛选为空统一显示轻量居中占位状态并支持刷新。应用详情页移除「UI 引擎」与「最低系统」两行。
  - **Gitee Issue 标签约定**：分类标签含 `新功能 / 功能 / 建议 / 需求 / feature` 归为「新功能」，含 `bug / 缺陷 / 故障 / 修复 / fix` 归为「Bug 修复」，无匹配归为「问题反馈」；状态标签含 `已确认 / 已采纳 / 已收录` → 已确认（2/5）、`开发中 / 进行中 / 处理中` → 开发中（3/5）、`待发版 / 待发布 / 待更新` → 待发版（4/5）、`已发布 / 已完成 / 已修复` 或已关闭 → 已发布（5/5），无状态标签且打开 → 待确认（1/5）。
- **应用个性化持久化**：`AppGraph.appearanceRepository` 持有 `AppearanceSettings(themeMode, autoDarkMode, dynamicColor, advancedMaterial, materialStyle, predictiveBack, hapticFeedback)`，`LuminaApp` 用它初始化 `AppThemeState`，每个 setter 变化即经 `Repository.update()` 写入 `SharedPreferences("lumina_appearance")`。`LuminaTheme` 通过 `isSystemInDarkTheme()` + `effectiveDark()` 决定实际深浅色；设置入口在自动切换开启时显示「跟随系统」。
- 聊天页视觉优化：顶栏副标题精简为单行（角色会话「角色 · 模型」、普通会话「模型名」，过长模型名保留尾部），时间戳改为每组消息上方居中并**按 5 分钟间隔分组显示**（`shouldShowMessageTime`：首条消息或与上一条相隔 ≥5 分钟才显示），组内分段气泡间距收紧；纯错误气泡使用浅红底 + 信息图标；输入栏发送键在可发送时为主色、生成中变为错误色停止键。

### 4.4 设置搜索架构（`SettingsCatalog`）

- `SettingsCatalog.items: List<SettingItem>` 是**唯一数据源**：每项含 `id / page / title / summary / keywords / icon / iconTint / targetPage`，同时供设置首页入口、二级页内容与搜索使用。
- **约定：任何新增设置项必须先注册进 `items`**（含中英文同义 `keywords`），页面与搜索天然同步，避免「加了设置但搜不到」。
- `search(query)`：空格分词多词 AND；评分排序 = 标题精确 100 / 前缀 80 / 包含 60 / 关键词精确 55 / 关键词包含 35 / 摘要 30 / 所在页标题 12；标题命中词在结果行用主色文字 + 浅色底高亮。
- 搜索结果点击后按 `targetPage`（无则按 `page`）跳转到对应二级页。

**搜索交互（HyperOS 形变搜索页）**

- 保留设置页左上角大标题「设置」与副标题；搜索栏由 `GlassPage.topContent` 作为独立玻璃层绘制在顶栏下方（不塞进顶栏 `bottomContent`，避免双层玻璃叠加），随顶栏展开/收起自动贴附在顶栏底部并保持固定可见。组件为 `LuminaGlassSearchField`（`LuminaGlassContainer` 采样背景模糊 + `GlassTextField`，高度 46dp、圆角 23dp）；总高度 58dp 计入列表顶部留白，列表滚动时内容从搜索栏下方穿过并被模糊。
- 点击搜索栏后触发 `searchActive` 状态与 320ms `FastOutSlowInEasing` 进度动画：
  - 搜索框从固定搜索栏位置**平滑上移并收窄**到顶部（`statusBar + 12dp`，右侧让出 44dp 关闭钮 + 10dp 间距），顶层浮层用 `offset + width` 实现形变。
  - 关闭钮为 44dp 圆形 `secondaryContainer` + `MiuixIcons.Close`，随进度淡入；底层设置列表 `alpha = 1 - progress` 淡出。
  - 搜索内容层以 `colors.surface` 铺底、`alpha = progress` 淡入，`imePadding()` 适配键盘；激活后自动请求焦点并弹出软键盘。
- 空关键词展示「搜索记录」：`FlowRow` 流式白色圆角胶囊（`surfaceContainer`，圆角 22dp，内边距 20dp × 11dp），居中「清除搜索记录」；点击历史词立即写入输入框并搜索。
- 关键词非空展示「搜索结果 · N」+ `LuminaCard` 结果行 / `EmptySearchCard`。
- 搜索历史由 `SearchHistoryRepository` 持久化到 SharedPreferences `lumina_search_history`（key `history`，JSON 数组，最多 12 条，置顶去重）；首次启动种子为「主题 / 深色模式 / 高级材质 / 柔光玻璃 / 版本 / 头像」；点击历史、键盘搜索、点击结果或关闭时会把非空关键词写入历史。
- 激活期间 `LuminaApp` 隐藏底部导航栏；按 X、系统返回、点击结果跳转或切换 Tab 都会退出搜索并清除焦点、收起键盘。

### 4.5 聊天与生成流程（`ChatEngine`）

1. **发送**：输入栏发送 → `ChatEngine.send(sessionId, text)` 追加 `User` 消息 → 取「当前用户消息及之前的历史」组装上下文（system prompt 每次由 `buildSystemPrompt(session, profileRepository.profile.value, nowMillis = clock(), includeCurrentTime = config.timeAwareness, sessionFirstMessage = 本会话首条用户消息)` 动态生成：注入【当前会话】锚定真实的第一条用户消息、禁止编造聊天记录与消息时间；**时间感知**开启时在系统提示词末尾追加实时格式化的系统时间「yyyy年M月d日 星期X HH:mm（时区，UTC±hh:mm）」并提醒模型以此为准；开关状态由 `AiSettingsRepository` 持久化到 `lumina_ai_settings / time_awareness`，默认开启；普通对话与角色对话均生效；仅保留 `User` 与 `COMPLETED/STOPPED` 且有内容的 `Assistant`；`ChatContextAssembler` 先把分段回复产生的连续纯文本 assistant 气泡合并成一条完整回合，再按最近完整用户回合裁剪，最多 80 条 / 40000 字符，绝不拆散 tool_calls 与工具结果，当前用户消息始终保留）→ `OpenAiCompatibleService.streamChat` 发 `POST {baseUrl}/chat/completions`（`stream=true`），解析 SSE `choices[0].delta.content`（`JSONObject.stringOrNull` 过滤 `content: null` 尾块，避免回复末尾出现字面量 `null`）；同时解析 `finish_reason`：既无 `[DONE]` 也无 `finish_reason` 就 EOF 视为连接提前中断并自动重试；`tool_calls / length / content_filter / repetition_truncation` 等异常结束原因会显式提示或重试，避免把半句话静默当完整回复；MiMo（含自定义地址指向小米官方接口）统一关闭 `thinking`，避免默认思维链占用输出长度。
2. **微信式分段回复**：`ReplySegmenter`（`softMinChars=44`、`maxChars=170`；按空行、句末标点、单换行、硬切分段，```` ``` ```` / `~~~` 围栏代码块整体不拆）在流式文本中切出完整段落，每段作为一条独立 `Assistant` 消息（共享同一 `replyTo`），每段完成后延迟 420ms 再追加下一段。设置里关闭「分段回复」时整段流式输出在一个气泡中。
3. **应用级生成**：`ChatEngine` 跟随应用生命周期，离开聊天页不中断；`ChatScreen` 通过 StateFlow 观察消息流，流式期间显示三点 `TypingBubble`，生成中发送键切换为停止按钮，停止用 `NonCancellable` 保留已生成分段并标记「已停止生成」。
4. **失败与自动重试**：网络 / 超时 / 429 / 5xx 等可重试错误由 ChatEngine 自动重试，最多 MAX_REPLY_RETRIES=5 次：流式读取用无限缓冲（Channel.UNLIMITED）避免分段停顿导致 delta 丢失，读取阶段 IOException 统一映射为中文网络错误；重试前**保留同一 replyTo 的半成品**，保留已输出分段与流式气泡，延迟 1.5s 后按同一上下文重新生成，仅当重试第一次收到新内容时才原地替换旧内容；重试期间通过 notices: SharedFlow<ChatNotice> 向聊天页推送「请求失败，正在自动重试（n/5）…」「重试成功」等提示，由 Miuix SnackbarHost 短暂展示；达到上限或遇到 401 等不可重试错误时，若已有流式半成品则原地标记 FAILED、保留已生成文本并在气泡内追加错误文案（含已自动重试次数），若已有完整分段则在末尾追加错误气泡并提示「生成中断，已保留已生成内容」，不提供手动重试按钮。停止生成（含重试等待中）保留已生成内容并标记「已停止生成」。
5. **视图模型路由**：组装上下文后若任意一轮含图片（`imageDataUrl != null`），本次请求自动改用 `config.effectiveVisionModel`（单独配置的视图模型；未配置时沿用主模型）；未单独配置且主模型为空/不可用时在气泡与 Snackbar 中提示前往模型服务配置视图模型。文字上下文不含图片时使用主模型。
6. **Markdown 与复制**：`LuminaMarkdown` 轻量渲染标题、无序/有序列表、引用、围栏代码块（语言标签 + 复制按钮）、行内粗体 / 删除线 / 行内代码 / 链接；支持**长按气泡整条复制**（`combinedClickable` + 长按震动，配合系统剪贴板提示），代码块自带复制按钮保留。
7. **滚动与键盘**：首进会话滚到底；`LazyColumn` 追加 `.imePadding()` 适配软键盘；用户不在底部时显示「回到底部」悬浮按钮（`MiuixIcons.ChevronForward` 旋转 90°）；顶栏随列表滚动淡入 `surfaceContainer` 渐变遮罩（`GlassPage(topBarScrim=…)`），避免消息透出顶栏。
8. **会话管理**：消息页支持新建对话弹窗（单选「普通对话」或已保存角色提示词；会话卡在预览上方显示「角色 · 角色名」标签）、每分钟相对时间；会话卡「更多」支持重命名、删除（删除前停止该会话生成并弹确认对话框）；聊天页支持清空对话确认。聊天页顶栏右侧为「对话操作」聚合入口（更多按钮）：内含「搜索消息」与「清空对话」；消息搜索在当前会话内按关键词匹配消息正文（忽略大小写、合并空白换行），结果按从新到旧展示角色、时间与高亮摘要，点击结果关闭搜索并滚动到对应消息、短暂高亮定位。角色会话顶栏副标题为「角色名 · 服务商 · 模型」，输入栏 placeholder 为「给 角色名 发消息…」。
9. **角色提示词**：设置首页入口显示已保存数量（`N 个` / `未创建`），搜索关键词覆盖 角色 / 扮演 / 人设 / 提示词 / 角色卡 / prompt / roleplay / persona；`RolePromptsScreen` 在同一页面切换列表与编辑器，列表提供空状态卡片与玻璃 FAB，编辑器含名称、多行角色提示词、用户认知模式开关（沿用「我的信息」显示当前资料预览，或单独填写自定义认知）、保存与删除确认。
10. **单会话内长期记忆（自动压缩，无 UI）**：记忆随 `ChatSession.memory`（`summary` 滚动摘要 + `facts` 关键事实 + `coveredMessageId` + `updatedAt`）保存在本地 `lumina_chat_store.json`，不跨会话共享，删除/清空会话自动清空。每次回复完整结束后由 `ChatEngine.scheduleMemoryUpdate` 在后台（`Mutex` 串行）调用当前主模型做一次短请求：保留最近 16 轮（约 8 次问答）原文，距离上次覆盖新增至少 6 轮或 2400 字才触发；单次最多读取 12000 字较早对话，模型输出「【摘要】/【关键事实】」结构化文本（摘要上限 1200 字，事实最多 12 条 × 60 字，过滤敏感信息），合并时增量覆盖到 `coveredMessageId`；请求失败静默保留旧记忆，清空会话或记忆版本变化时放弃结果。之后发送时 `buildSystemPrompt` 注入【本会话长期记忆】，`buildTurns` 只从 `coveredMessageId` 之后取原始消息（系统提示词与原文上下文共用同一份记忆快照），再经原有 80 条 / 40000 字裁剪兜底。

### 4.6 实况通知（Android Live Updates）

- **入口与开关**：设置首页新增「实况通知」（绿色 `MiuixIcons.Update`，动态值「已开启 / 已关闭」）→ `LiveNotificationScreen`：AI 回复实况通知开关（SharedPreferences `lumina_live_notifications / enabled`，默认开）、通知权限状态（Android 13+ `POST_NOTIFICATIONS`，未授权时请求权限，已授权点击跳系统通知设置）、实况通知权限状态（Android 16+ 读取 `NotificationManagerCompat.canPostPromotedNotifications()` 并可跳转实况通知设置；旧版本显示「需 Android 16」）、「测试实况通知」约 12 秒演示（可点「结束测试」或通知上的「结束测试」停止）。权限状态在 `ON_RESUME` 刷新，未授权点测试会先申请权限并在授权后自动开始演示。
- **控制器**：`AppGraph` 持有进程级 `LiveNotificationController`，监听 `ChatEngine.generating`、`ChatRepository.sessions / messagesBySession` 与上述开关；`ActiveGeneration.startedAt` 用于在多会话并发生成时选择最近发起的一条作为通知主体。流式更新通过 `conflate()` 合并并每 250ms 节流刷新，避免通知风暴。
- **Android 16+ 原生 Live Updates**：使用 AndroidX Core 1.18.0 `NotificationCompat` 统一构建：`ProgressStyle().setProgressIndeterminate(true).setStyledByProgress(false)` + `setShortCriticalText("回复中"/"重试中")` + `setRequestPromotedOngoing(true)` + `setOngoing(true)` + `setSilent(true)` + `setOnlyAlertOnce(true)` + `setCategory(CATEGORY_PROGRESS)`；Manifest 声明 `POST_NOTIFICATIONS` 与 `POST_PROMOTED_NOTIFICATIONS`。当系统 `canPostPromotedNotifications()` 为 true 时由系统升级为实况卡片（Live Updates，通知抽屉置顶展示，锁屏/状态栏由系统按实况样式呈现）；Android 13–15 或未允许时同一通知自动回退为普通不确定进度通知，渠道 `lumina_live_reply`（IMPORTANCE_LOW、无声音、无震动、锁屏公开）。
- **通知内容**：标题「Lumina 助手」、副标题「Lumina · AI 回复 · 模型名」；尚未输出正文时显示「正在思考「问题摘要」」，流式输出时显示末尾 64 字符摘要（去除 Markdown 符号），重试时优先显示「请求失败，正在自动重试（n/5）…」。通知带一个「停止」action（`LiveNotificationActionReceiver` 非导出 receiver → 调用 `ChatEngine.stop`），点击通知通过 `EXTRA_OPEN_SESSION_ID` 回到对应会话（`MainActivity` → `LuminaApp` 选中消息 Tab 并校验会话存在后打开）。
- **结束与后台收敛**：生成结束（完成 / 失败 / 用户停止）时若应用在前台直接取消进行中的实况通知；若在后台则收敛为普通「回复完成 / 生成失败」通知（`NOTIFICATION_ID_DONE`，autoCancel，点击进入会话；用户手动停止不提醒）。应用回到前台时 `AppGraph.setAppForeground(true)` 触发 `onAppForeground()` 清理完成通知。
- **测试**：`LiveNotificationFormatterTest` 覆盖尾部摘要、等待首字提示、长问题截断、空文案与重试优先。

### 4.7 MCP 工具调用

- **传输与协议**：安卓无法直接拉起 `stdio` 子进程，第一版只实现 **Streamable HTTP**（MCP `2025-03-26`）：向用户填写的地址（IP/域名 + 端口 + 路径，通常 `/mcp`）`POST` JSON-RPC 2.0，`Accept: application/json, text/event-stream`，兼容普通 JSON 与 SSE（`data:` JSON 事件）响应；握手顺序 `initialize` → `notifications/initialized` → `tools/list`（`nextCursor` 翻页），保存响应头 `Mcp-Session-Id` 并在后续请求携带 `Mcp-Session-Id` / `MCP-Protocol-Version`；工具调用为 `tools/call`，会话失效（404）自动重新 `initialize` 重试一次。
- **鉴权与网络**：编辑页单行鉴权输入框（冒号前为请求头名，例如 `Authorization: Bearer xxx`，留空无鉴权），整行用 `SecretCipher` 加密后存入 `filesDir/lumina_mcp_servers.json`；`AndroidManifest` 保留 `usesCleartextTraffic="true"` 仅用于支持局域网 `http://192.168.x.x:端口/mcp` 的 MCP 服务；AI 模型地址校验强制 `https://`（仅 `localhost` / `127.0.0.1` 允许 `http://`），避免 API Key 通过明文网络发送；不信任自签名 HTTPS 证书。手机上的 `127.0.0.1` 指手机自身。
- **设置页**：`Settings → MCP 服务`（总目录注册 `mcp.entry`，搜索关键词覆盖 MCP / 服务器 / 工具 / 局域网等）→ 服务器列表（名称、地址、状态/工具数、启用开关，进入时自动连接启用但未连接的服务器；失败显示中文原因）→ 新建/编辑页（名称、地址、鉴权、启用开关；底部并排悬浮「连接诊断」与主操作条「保存并连接」，连接诊断实时测试当前输入并显示协议 / 延迟 / 工具列表）。状态文案包括地址格式、权限 401/403、路径 404、非 MCP 响应、超时与局域网不可达等。
- **对话链路**：发送前 `McpClientManager.availableTools()` 取已启用服务器工具（连接缓存 5 分钟，多服务器并行；失败只记录状态、不阻塞聊天）；`McpToolCodec` 生成 `[a-zA-Z0-9_-]` 且不超过 64 字符的暴露名（`mcp_<serverId>_<tool>_<短哈希>`）并转成 OpenAI `tools`（function.name / description / parameters=inputSchema，移除 `$schema/$id/title` 等元数据以兼容严格网关）；系统提示词同时注入「可用的 MCP 工具」清单与调用要求，明确告诉模型可以把它们当工具使用；请求显式带 `tool_choice=auto`；`AiService` 流式解析 `delta.tool_calls`（按 `index` 累加 `id/name/arguments`）并通过 `AiStreamEvent.ToolCalls` 返回；`ChatEngine` 执行对应 MCP `tools/call`，把 assistant `tool_calls` 与 role=tool 的结果实时回传模型继续作答（工具调用 id 跨轮去重，assistant 空内容发送空字符串兼容 DeepSeek 等网关）；参数非 JSON、工具 `isError`、服务器超时/断连均转为错误文本回传模型继续作答；单个工具结果回传截断 8000 字符、落盘展示截断 4000 字符；最多连续 **5 轮**工具调用，超过则以不可重试错误结束并保留已有内容。仅最终自然语言回复进入现有分段/流式气泡/自动重试流程，停止生成会取消模型请求与 MCP HTTP 调用。
- **过程展示**：工具调用记录作为 `ChatMessage.toolCalls`（`ToolCallRecord`）随 AI 消息持久化，`FileChatRepository` 写入本地 JSON，后续对话按标准 `assistant.tool_calls + role=tool` 还原历史；`ChatScreen` 在 AI 气泡内渲染可展开的工具卡片，实时显示调用中（转圈）/ 已完成（绿色对勾 + 耗时）/ 失败（红色错误），点击展开查看工具标识、格式化参数与返回结果；停止 / 失败时把仍在运行的工具标记为中断，生成完成后卡片保留在聊天记录中。
- **测试**：`McpModelsTest` 覆盖局域网地址与鉴权校验、工具名清洗边界、SSE data 解析；`SessionMemoryEngineTest` 覆盖压缩触发阈值、最近窗口保留、按 `coveredMessageId` 增量覆盖、连续助手分段合并与失败消息跳过、字符预算截断、模型输出解析与提示词注入；`RolePromptPromptBuilderTest` 覆盖 MCP 工具提示词与会话长期记忆注入。

### 4.8 主动消息

- **入口与设置**：设置首页「对话体验」组新增「主动消息」（动态值已开启 / 已关闭）→ `ProactiveSettingsScreen`：总开关（显示下次触发时间或已暂停）、会话选择（用户自行勾选需要开启的会话，显示未读红点）、发送频率（`LuminaDropdownPopup`）、免打扰时段（自定义开始与结束时间，支持跨天）、新消息通知开关、通知权限（区分运行时权限 / 系统总开关 / 渠道禁用，运行时权限已授予后直接跳系统设置）、省电策略、发送记录与清空记录，底部悬浮「立即试一次」按钮；所有设置项均已注册进 `SettingsCatalog`，支持全局搜索。
- **调度与生成**：`ProactivePlanner` 按频率生成随机间隔；`ProactiveScheduler` 使用 WorkManager 链式单次任务，避免常驻；`ProactiveMessageWorker` 触发 `ProactiveRunner`，校验总开关、至少一个已选会话、免打扰时段与每日上限后，通过 `ChatEngine.generateProactiveReply` 注入角色、时间与会话记忆生成一条简短消息；不调用 MCP，成功后写入原会话并更新消息页未读红点；`ProactiveNotifier` 使用独立通知渠道，`ProactiveMessageRepository` 持久化设置与最近发送记录。
- **立即试一次**：仍要求总开关开启且至少选择一个会话，跳过随机间隔、免打扰与每日上限，但仍检查模型配置、会话是否正在生成、应用前后台与通知权限；生成期间用户修改频率时，后续随机间隔采用最新设置。

### 4.9 应用更新

- **版本源**：`UpdateManager` 优先请求 Gitee Releases API `GET /api/v5/repos/huaimenga/lumina/releases?per_page=20`，保留正式版与符合 `-NNb` 规则的测试版，按版本号倒序保存原始列表；检查更新时 `buildDisplayReleases` 根据「接受测试版」开关生成可见列表：关闭时过滤所有测试版，开启时包含测试版；正式版更新日志自动合并其上一正式版（如 `1.3.2` 对应 `1.3.1`）之后的所有 `-NNb` 测试版内容并按行去重。读取 `.apk` 附件的 `browser_download_url`、`created_at` 与 `body` 更新说明。公开 API 受 IP 限流（60 次/小时）或异常时，自动回退解析 Gitee 发布页 HTML（`release-tag-item`、`textarea.content` 与 APK 下载链接）；成功结果写入 `lumina_update_cache`，开关状态写入同一 SharedPreferences 的 `accept_beta`，启动时先加载缓存日志，避免临时检查失败导致更新页空白。
- **触发方式**：`MainActivity.onCreate` 调用 `autoCheck()` 静默检查一次，仅发现新版本时弹出更新弹窗；「设置 › 更新」进入独立更新页，展示版本概览卡、历史版本列表与底部玻璃「检查更新」按钮：顶部版本卡展示已是最新或待更新版本，点击后以竖向卡片翻面动画查看该版本日志；下方列出其他历史版本，点击历史版本卡进入全部更新日志并定位到对应版本。状态覆盖检查中 / 发现新版本 / 发现测试版 / 下载进度 / 更新已下载 / 已是最新 / 检查失败；下载进度通过 `LuminaGlassFloatingButton` 的 `progress` 参数在按钮内自左向右以双层水波前沿填充（波幅 3.5dp，波峰相位 1.4s 循环，首尾自动收敛为纯色填充）；历史版本条目标题始终显示版本类型徽标：`-NNb` 为蓝色「测试版」，其余正式版为灰色「正式版」。
- **下载与安装**：使用 OkHttp 下载到 `cacheDir/updates/`，下载完成先校验 APK 包名与当前应用一致，再经 `FileProvider` 交给系统安装器；首次需在系统设置中允许「安装未知应用」，返回后继续安装。更新只在 Release 包启用，Debug 包与 Release 包 applicationId 不同，不能互相覆盖安装。
- **发布约定**：`-NNb`（如 `1.3.1-01b`、`1.3.1-02b`）统一表示测试版（beta），不是正式版补丁。已发布 `1.3.1` 后、下一个正式版为 `1.3.2` 时，中间测试版命名为 `1.3.1-01b`、`1.3.1-02b`…，其更新内容累加后作为 `1.3.2` 的更新日志（`1.3.2` 自身 body 在前，随后按测试版序号合并并去重）。版本顺序为 `1.3.1 < 1.3.1-01b < 1.3.1-02b < 1.3.2`。默认不接收测试版，只有开启「应用详情 › 接受测试版」的用户才会收到 `-NNb` 更新；关闭开关会过滤测试版并撤回未完成的测试版更新提示。APK 作为附件上传；新版本 APK 需沿用同一 release 签名证书，并递增 `versionCode` 与 `versionName`。

---

## 5. 工程规范

### 5.1 分层与命名

- 包名按职责分：`feature/<页面>`、`core/designsystem/{token,theme,wallpaper,component}`、`core/<能力>`、`data/{model}`。
- Composable：公开页面用 `XxxScreen`；designsystem 组件用 `Lumina*` 前缀（Miuix 原生组件直接保留原名）；私有局部组件不加前缀。
- 文件只放与其同名的公开声明 + 紧邻的私有实现。
- 注释写「为什么」而不是「是什么」；KDoc 中文。

### 5.2 硬性约束（由 `checkUiConstraints` 自动校验）

| 规则 | 说明 |
| --- | --- |
| 只用 Miuix | 禁 `androidx.compose.material3` / `androidx.compose.material.` / `androidx.compose.material.icons` |
| 弹层只用 Miuix | 禁 `Toast`、`AlertDialog`、`Dialog`、`PopupWindow` |
| feature 不写死颜色 | 禁 `Color(0x...)`，取 `MiuixTheme.colorScheme` |
| 背板边界 | feature（除 `feature/home`）禁 `rememberLayerBackdrop` / `layerBackdrop(`；只能透传注入的 `LayerBackdrop` |
| 玻璃边界 | `core/designsystem/` 之外禁出现 `.glass.` |

新增玻璃形态（例如以后做悬浮工具条）时：先在 `core/designsystem/component` 加封装组件，再由 feature 调用。

### 5.3 尺寸 / 颜色 / 动效

- 尺寸、圆角、时长取 `LuminaTokens`；颜色取 `MiuixTheme.colorScheme`；字阶取 `MiuixTheme.textStyles`；设置图标彩色底取 `LuminaTokens.Tint`（Blue / Purple / Green / Orange / Red / Teal / Gray），feature 不写裸色值。
- 判断深浅色用 `colorScheme.background.luminance() < 0.5f`（Miuix 不暴露 `isDark`）。
- 图标用 `MiuixIcons.<Name>`（`top.yukonga.miuix.kmp.icon.extended.<Name>` 需逐个 import）。

### 5.4 新增页面步骤

1. 在 `feature/<name>/` 新建 `XxxScreen.kt`，入口为 `XxxScreen(backdrop: LayerBackdrop, …)`。
2. 页面内部用 `GlassPage(title, subtitle, backdrop, scrollBehavior, isContentScrolled, …)`；`scrollBehavior = remember { MiuixScrollBehavior() }`，列表 `Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)`，`isContentScrolled = listState.canScrollBackward`（大标题收起判断）。
3. 若是一级 Tab：在 `core/navigation/AppTab.kt` 加枚举值，在 `LuminaApp` 的 `when` 里接入并分配一块独立 `rememberLayerBackdrop()`。
4. 若是设置二级页：在 `SettingsCatalog.SettingsPage` 加枚举值 → 在 `items` 注册入口项（含 keywords）→ 新建 `XxxScreen(backdrop, onBack)`（`GlassPage(expandable=false, reserveBottomNav=false, onBack=…)`）→ 在 `LuminaApp` 的设置二级页 `when` 中接入，共用 `settingsSubBackdrop`。
5. 跑 `./gradlew :app:testDebugUnitTest :app:assembleDebug checkUiConstraints`。

---

## 6. 构建环境

- JDK 17+（推荐 21），Gradle 9.9.2 wrapper 已随工程携带。
- Android SDK 路径通过根目录 `local.properties` 中的 `sdk.dir` 指定。
- Release 签名读取根目录 `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`）。签名文件与配置均已在 `.gitignore` 中忽略，请勿提交。

---

## 7. 扩展点（下一步）

| 方向 | 落点 |
| --- | --- |
| 更多模型参数 | 在 `AiSettingsRepository` / `ChatSettingsScreen` 增加 temperature、max_tokens 等配置并透传到 `OpenAiCompatibleService.buildChatRequest` |
| 推理展示 | 解析 SSE 中 `reasoning_content` 并按需展示思维链（工具调用已通过 MCP 实现） |
| 消息导出/搜索 | 基于 `FileChatRepository` 的 JSON 结构增加导出与全文检索 |
| 个性化备份/迁移 | 在 `AppearanceRepository` 上增加导出/导入或迁移到 DataStore |
| 新玻璃组件 | 先在 `core/designsystem/component` 封装（如 Miuix 后续提供 `GlassCard` 或 `GlassBottomSheet`） |
| 模块化 | 当前单 `:app`；业务变复杂后可拆 `:core:designsystem`、`:core:data`、`:feature:*` |

### 已知限制

- 仅支持文本与图片对话、OpenAI 兼容 Chat Completions（不含语音、reasoning 展示）；发图依赖主模型或单独配置的视图模型支持 `image_url`，不支持图片的模型请到「模型服务」关闭「沿用主模型」单独指定。MCP 第一版只支持 Streamable HTTP（不支持 stdio、旧版 HTTP+SSE、Resources/Prompts/Sampling 与 OAuth 浏览器授权）；模型服务商需支持 OpenAI `tools/tool_calls` 协议，且加密后的 MCP 鉴权头在卸载重装或清除应用数据后无法恢复。
- 会话与设置存本地 JSON / SharedPreferences，无云同步；删除应用数据会同时清空会话与 Keystore 密钥（密文将不可恢复，需重新填写 API Key）。
- 外观与交互设置（主题 / 自动深色 / 高级材质 / 材质风格 / 动态取色 / 预测性返回 / 触感反馈）已通过 `AppearanceRepository` 持久化，个人资料（昵称、头像、邮箱、性别、国家）亦已持久化。
- Debug 与 Release 均可构建；Release 未开启混淆（`isMinifyEnabled = false`），签名由本地 `keystore.properties` 提供。Manifest 已开启 `usesCleartextTraffic="true"` 以支持局域网明文 MCP，HTTPS 仍正常可用；应用内更新只接受 `https://gitee.com` 的安装包，并在安装前校验包名与签名证书。

---

## 8. 文档与预览

- UI 规范：[`docs/UI_SPEC.md`](docs/UI_SPEC.md)
- 截图（`docs/`，模拟器 1080×2400 实拍，均为 HyperOS 新配色）：
  - 浅色：`preview-messages.png`、`preview-settings.png`、`preview-search.png`、`preview-search-result.png`、`preview-profile.png`、`preview-profile-avatar.png`、`preview-profile-gender.png`、`preview-profile-email.png`、`preview-profile-country.png`、`preview-personalization.png`、`preview-modelservice.png`、`preview-modelservice-vision.png`、`preview-chatsettings.png`、`preview-roleprompts-settings.png`、`preview-roleprompts-list.png`、`preview-roleprompts-editor.png`、`preview-roleprompts-messages.png`、`preview-roleprompts-newdialog.png`、`preview-roleprompts-chat.png`、`preview-roleprompts-delete.png`、`preview-dropdown-provider.png`、`preview-dropdown-material.png`、`preview-fab-softglass.png`、`preview-fab-softfrost.png`、`preview-appdetail.png`、`preview-appdetail-mid.png`、`preview-appdetail-scrolled.png`、`preview-chat.png`、`preview-chat-photo.png`、`preview-chat-retry.png`、`preview-chat-failed.png`
  - 深色：`preview-personalization-dark.png`、`preview-appdetail-dark.png`

---

## 9. 开源协议

本项目基于 [Apache License 2.0](LICENSE) 开源。