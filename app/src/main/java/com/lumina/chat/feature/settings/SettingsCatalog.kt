package com.lumina.chat.feature.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.lumina.chat.core.i18n.tr
import androidx.compose.ui.graphics.vector.ImageVector
import com.lumina.chat.BuildConfig
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Create
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Update

/**
 * 设置页面（含二级页）。
 * [title] / [subtitle] 同时用于 GlassPage 顶栏和搜索结果里的「归属路径」。
 */
enum class SettingsPage(val titleZh: String, val subtitleZh: String) {
    Main("设置", ""),
    Profile("我的信息", "头像、昵称与账号资料"),
    Personalization("应用个性化", "主题、材质、交互与触感"),
    ModelService("模型服务", "服务商、模型与联网能力"),
    McpServers("MCP 服务", "连接服务器并管理工具"),
    RolePrompts("角色提示词", "管理角色扮演提示词"),
    Chat("对话设置", "输入、对话能力与消息存储"),
    Proactive("主动消息", "随机时间主动发消息"),
    LiveNotification("实况通知", "回复进度与系统权限"),
    Update("更新", "检查新版本与更新日志"),
    Feedback("问题反馈", "交流群、反馈与开发进度"),
    AppDetail("应用详情", "版本与基础信息"),
}

/**
 * 一个设置项（既是页面上的行，也是搜索索引里的一条记录）。
 *
 * @param id 全局唯一；页面与搜索都通过这个 id 取标题与说明，避免文案两处漂移
 * @param page 该项属于哪个设置页面；主页面入口通过 [targetPage] 指向二级页
 * @param title 行标题 / 控件标题
 * @param summary 副标题 / 说明；同时参与搜索
 * @param keywords 同义词、英文名、旧称等补充搜索词（例如「深色」要能搜到「主题模式」）
 * @param icon / [iconTint] 主页面入口行左侧的彩色图标底板
 * @param targetPage 非空表示在主页面点击后进入该页
 */
data class SettingItem(
    val id: String,
    val page: SettingsPage,
    val titleZh: String,
    val summaryZh: String = "",
    val keywords: List<String> = emptyList(),
    val icon: ImageVector? = null,
    val iconTint: Color = LuminaTokens.Tint.Gray,
    val targetPage: SettingsPage? = null,
)

/** 设置首页的一组卡片；[title] 为空时就是 HyperOS 那种无标题分组卡片 */
data class SettingsSection(
    val title: String? = null,
    val itemIds: List<String>,
)

/**
 * 设置总目录（单一数据源）。
 *
 * 约定：**以后新增任何设置项，都必须先在 [items] 里注册**，页面标题/说明也从这里取，
 * 首页分组在 [sections] 中引用 id。因为 [search] 直接遍历 [items] 做匹配，
 * 新增项只要注册进目录就天然可被搜索，不需要再单独维护一份搜索列表。
 */
object SettingsCatalog {

    // ---- 主页面入口 ----
    const val ID_PROFILE = "profile.account"
    const val ID_PERSONALIZATION = "personalization.entry"
    const val ID_MODEL_SERVICE = "modelService.entry"
    const val ID_MCP_SERVERS = "mcp.entry"
    const val ID_ROLE_PROMPTS = "rolePrompts.entry"
    const val ID_CHAT = "chat.entry"
    const val ID_PROACTIVE = "proactive.entry"
    const val ID_LIVE_NOTIFICATION = "liveNotification.entry"
    const val ID_UPDATE = "update.entry"
    const val ID_FEEDBACK = "feedback.entry"
    const val ID_APP_DETAIL = "appDetail.entry"

    // ---- 个人资料（我的信息） ----
    const val ID_PROFILE_AVATAR = "profile.avatar"
    const val ID_PROFILE_NICKNAME = "profile.nickname"
    const val ID_PROFILE_EMAIL = "profile.email"
    const val ID_PROFILE_GENDER = "profile.gender"
    const val ID_PROFILE_COUNTRY = "profile.country"

    // ---- 应用个性化 ----
    const val ID_THEME_MODE = "personalization.themeMode"
    const val ID_AUTO_DARK = "personalization.autoDarkMode"
    const val ID_ADVANCED_MATERIAL = "personalization.advancedMaterial"
    const val ID_MATERIAL_STYLE = "personalization.materialStyle"
    const val ID_DYNAMIC_COLOR = "personalization.dynamicColor"
    const val ID_PREDICTIVE_BACK = "personalization.predictiveBack"
    const val ID_HAPTIC_FEEDBACK = "personalization.hapticFeedback"
    const val ID_LANGUAGE = "personalization.language"

    // ---- 模型服务 ----
    const val ID_CHAT_PROVIDER = "chat.provider"
    const val ID_CHAT_BASE_URL = "chat.baseUrl"
    const val ID_CHAT_API_KEY = "chat.apiKey"
    const val ID_CHAT_MODEL = "chat.model"
    const val ID_CHAT_FETCH_MODELS = "chat.fetchModels"
    const val ID_CHAT_VISION_REUSE = "chat.visionReuse"
    const val ID_CHAT_VISION_MODEL = "chat.visionModel"
    const val ID_CHAT_WEB_SEARCH = "chat.webSearch"
    const val ID_CHAT_TEST = "chat.test"
    // ---- 对话设置 ----
    const val ID_CHAT_SEGMENT = "chat.segment"
    const val ID_CHAT_SEND_ON_ENTER = "chat.sendOnEnter"
    const val ID_CHAT_TIME_AWARENESS = "chat.timeAwareness"
    const val ID_CHAT_STORAGE = "chat.storage"

    // ---- 主动消息 ----
    const val ID_PROACTIVE_ENABLED = "proactive.enabled"
    const val ID_PROACTIVE_SESSIONS = "proactive.sessions"
    const val ID_PROACTIVE_FREQUENCY = "proactive.frequency"
    const val ID_PROACTIVE_QUIET = "proactive.quiet"
    const val ID_PROACTIVE_NOTIFY = "proactive.notify"
    const val ID_PROACTIVE_PERMISSION = "proactive.permission"
    const val ID_PROACTIVE_BATTERY = "proactive.battery"
    const val ID_PROACTIVE_TEST = "proactive.test"
    const val ID_PROACTIVE_LOGS = "proactive.logs"

    // ---- 实况通知 ----
    const val ID_LIVE_ENABLED = "liveNotification.enabled"
    const val ID_LIVE_PERMISSION = "liveNotification.permission"
    const val ID_LIVE_PROMOTION = "liveNotification.promotion"
    const val ID_LIVE_TEST = "liveNotification.test"

    // ---- 应用详情 ----
    const val ID_APP_VERSION = "appDetail.version"
    const val ID_APP_PACKAGE = "appDetail.package"
    const val ID_APP_BETA = "appDetail.acceptBeta"

    val items: List<SettingItem> = listOf(
        // ---------- 主页面 ----------
        SettingItem(
            id = ID_PROFILE,
            page = SettingsPage.Main,
            titleZh = "我的信息",
            summaryZh = "头像、昵称、邮箱、性别与国家",
            keywords = listOf("账号", "个人资料", "头像", "昵称", "邮箱", "性别", "国家", "地区", "profile", "account", "avatar", "name", "email", "gender", "country"),
            targetPage = SettingsPage.Profile,
        ),
        SettingItem(
            id = ID_PERSONALIZATION,
            page = SettingsPage.Main,
            titleZh = "应用个性化",
            summaryZh = "主题、材质、交互与触感",
            keywords = listOf("主题", "深色", "浅色", "暗色", "夜间", "外观", "配色", "颜色", "自动切换", "跟随系统", "动态取色", "莫奈", "monet", "高级材质", "材质风格", "柔光玻璃", "轻柔透砂", "模糊", "玻璃", "预测性返回", "触感", "振动", "theme", "dark", "light", "appearance", "material", "predictive back", "haptic"),
            icon = MiuixIcons.Theme,
            iconTint = LuminaTokens.Tint.Purple,
            targetPage = SettingsPage.Personalization,
        ),
        SettingItem(
            id = ID_MODEL_SERVICE,
            page = SettingsPage.Main,
            titleZh = "模型服务",
            summaryZh = "服务商、模型与联网能力",
            keywords = listOf("模型", "获取模型", "模型列表", "拉取模型", "服务商", "供应商", "接口", "AI", "api", "key", "api key", "deepseek", "硅基流动", "siliconflow", "mimo", "小米", "openai", "自定义", "测试连接", "视图模型", "识图", "联网搜索", "web search", "deepseek-flash", "model", "provider", "service", "vision", "fetch models"),
            icon = MiuixIcons.Lock,
            iconTint = LuminaTokens.Tint.Teal,
            targetPage = SettingsPage.ModelService,
        ),
        SettingItem(
            id = ID_MCP_SERVERS,
            page = SettingsPage.Main,
            titleZh = "MCP 服务",
            summaryZh = "为对话连接可用的工具",
            keywords = listOf("mcp", "MCP", "服务器", "服务端", "工具", "工具调用", "函数调用", "streamable http", "http", "局域网", "鉴权", "server", "tool", "tools", "function", "link"),
            icon = MiuixIcons.Link,
            iconTint = LuminaTokens.Tint.Teal,
            targetPage = SettingsPage.McpServers,
        ),
        SettingItem(
            id = ID_ROLE_PROMPTS,
            page = SettingsPage.Main,
            titleZh = "角色提示词",
            summaryZh = "创建角色并用于新对话",
            keywords = listOf("角色", "扮演", "人设", "提示词", "系统提示词", "角色扮演", "prompt", "roleplay", "role", "persona", "角色卡"),
            icon = MiuixIcons.Create,
            iconTint = LuminaTokens.Tint.Orange,
            targetPage = SettingsPage.RolePrompts,
        ),
        SettingItem(
            id = ID_CHAT,
            page = SettingsPage.Main,
            titleZh = "对话设置",
            summaryZh = "输入、对话能力与消息存储",
            keywords = listOf("聊天", "对话", "回复", "流式", "分段回复", "分段发送", "回车发送", "联网搜索", "web search", "时间", "时间感知", "当前时间", "系统时间", "日期", "星期", "存储", "消息", "图片", "照片", "chat", "segment", "enter", "time", "clock", "date", "storage"),
            icon = MiuixIcons.Messages,
            iconTint = LuminaTokens.Tint.Blue,
            targetPage = SettingsPage.Chat,
        ),
        SettingItem(
            id = ID_PROACTIVE,
            page = SettingsPage.Main,
            titleZh = "主动消息",
            summaryZh = "随机时间给指定会话发消息",
            keywords = listOf("主动", "主动消息", "问候", "随机", "定时", "提醒", "消息", "通知", "proactive", "message", "notification"),
            icon = MiuixIcons.Messages,
            iconTint = LuminaTokens.Tint.Purple,
            targetPage = SettingsPage.Proactive,
        ),
        SettingItem(
            id = ID_LIVE_NOTIFICATION,
            page = SettingsPage.Main,
            titleZh = "实况通知",
            summaryZh = "回复进度与权限",
            keywords = listOf("实况", "实况通知", "实时更新", "实时活动", "通知", "状态栏", "胶囊", "锁屏", "灵动", "live update", "live updates", "notification", "progress", "promoted", "ongoing"),
            icon = MiuixIcons.Update,
            iconTint = LuminaTokens.Tint.Green,
            targetPage = SettingsPage.LiveNotification,
        ),
        SettingItem(
            id = ID_UPDATE,
            page = SettingsPage.Main,
            titleZh = "更新",
            summaryZh = "检查新版本与更新日志",
            keywords = listOf("更新", "检查更新", "新版本", "升级", "版本", "更新日志", "changelog", "update", "upgrade"),
            icon = MiuixIcons.Update,
            iconTint = LuminaTokens.Tint.Blue,
            targetPage = SettingsPage.Update,
        ),
        SettingItem(
            id = ID_FEEDBACK,
            page = SettingsPage.Main,
            titleZh = "问题反馈",
            summaryZh = "交流群、反馈与开发进度",
            keywords = listOf("问题反馈", "反馈", "建议", "bug", "交流群", "qq群", "频道", "github", "gitee", "issue", "联系", "feedback", "report", "community", "开发进度", "进度"),
            icon = MiuixIcons.Messages,
            iconTint = LuminaTokens.Tint.Green,
            targetPage = SettingsPage.Feedback,
        ),
        SettingItem(
            id = ID_APP_DETAIL,
            page = SettingsPage.Main,
            titleZh = "应用详情",
            summaryZh = "版本与基础信息",
            keywords = listOf("关于", "版本", "版本号", "包名", "引擎", "miuix", "about", "version", "info"),
            icon = MiuixIcons.Info,
            iconTint = LuminaTokens.Tint.Gray,
            targetPage = SettingsPage.AppDetail,
        ),

        // ---------- 我的信息 ----------
        SettingItem(
            id = ID_PROFILE_AVATAR,
            page = SettingsPage.Profile,
            titleZh = "头像",
            summaryZh = "从相册选择图片，或使用默认头像",
            keywords = listOf("头像", "照片", "图片", "相册", "更换", "avatar", "photo", "picture"),
        ),
        SettingItem(
            id = ID_PROFILE_NICKNAME,
            page = SettingsPage.Profile,
            titleZh = "昵称",
            summaryZh = "最多 16 个字符",
            keywords = listOf("昵称", "名字", "改名", "用户名", "nickname", "name"),
        ),
        SettingItem(
            id = ID_PROFILE_EMAIL,
            page = SettingsPage.Profile,
            titleZh = "邮箱",
            summaryZh = "账号联系邮箱",
            keywords = listOf("邮箱", "邮件", "电子邮箱", "email", "mail"),
        ),
        SettingItem(
            id = ID_PROFILE_GENDER,
            page = SettingsPage.Profile,
            titleZh = "性别",
            summaryZh = "男、女或保密",
            keywords = listOf("性别", "男女", "gender", "sex"),
        ),
        SettingItem(
            id = ID_PROFILE_COUNTRY,
            page = SettingsPage.Profile,
            titleZh = "国家或地区",
            summaryZh = "账号所属国家或地区",
            keywords = listOf("国家", "地区", "国家或地区", "所在地", "country", "region"),
        ),

        // ---------- 应用个性化 ----------
        SettingItem(
            id = ID_THEME_MODE,
            page = SettingsPage.Personalization,
            titleZh = "主题模式",
            summaryZh = "选择浅色或深色",
            keywords = listOf("主题", "主题模式", "模式", "浅色", "浅色模式", "深色", "深色模式", "暗色", "夜间", "外观", "theme", "mode", "dark", "light"),
        ),
        SettingItem(
            id = ID_AUTO_DARK,
            page = SettingsPage.Personalization,
            titleZh = "自动切换深色模式",
            summaryZh = "跟随系统深浅色自动切换",
            keywords = listOf("自动切换", "自动深色", "跟随系统", "深色", "浅色", "夜间", "系统", "自动", "auto", "system", "dark", "theme"),
        ),
        SettingItem(
            id = ID_ADVANCED_MATERIAL,
            page = SettingsPage.Personalization,
            titleZh = "高级材质",
            summaryZh = "为界面启用模糊与玻璃效果",
            keywords = listOf("高级材质", "材质", "模糊", "玻璃", "渲染", "磨砂", "透砂", "柔光玻璃", "玻璃效果", "material", "glass", "blur", "effect"),
        ),
        SettingItem(
            id = ID_MATERIAL_STYLE,
            page = SettingsPage.Personalization,
            titleZh = "材质风格",
            summaryZh = "柔光玻璃或轻柔透砂",
            keywords = listOf("材质风格", "材质", "风格", "柔光玻璃", "柔光", "玻璃", "轻柔透砂", "透砂", "磨砂", "毛玻璃", "material", "style", "glass", "frost"),
        ),
        SettingItem(
            id = ID_DYNAMIC_COLOR,
            page = SettingsPage.Personalization,
            titleZh = "动态取色",
            summaryZh = "启用莫奈配色",
            keywords = listOf("动态取色", "莫奈", "monet", "取色", "配色", "主题色", "种子色", "品牌色", "颜色", "color"),
        ),
        SettingItem(
            id = ID_PREDICTIVE_BACK,
            page = SettingsPage.Personalization,
            titleZh = "预测性返回",
            summaryZh = "返回手势预览上一页",
            keywords = listOf("预测性返回", "返回手势", "手势返回", "返回动画", "边缘返回", "predictive back", "back", "gesture"),
        ),
        SettingItem(
            id = ID_HAPTIC_FEEDBACK,
            page = SettingsPage.Personalization,
            titleZh = "触感反馈",
            summaryZh = "点击与切换时轻微振动",
            keywords = listOf("触感", "触感反馈", "振动", "震动", "反馈", "haptic", "vibrate", "feedback"),
        ),

        SettingItem(
            id = ID_LANGUAGE,
            page = SettingsPage.Personalization,
            titleZh = "应用语言",
            summaryZh = "选择应用界面语言",
            keywords = listOf("语言", "中文", "英文", "英语", "简体中文", "english", "language", "locale", "chinese"),
        ),

        // ---------- 模型服务 ----------
        SettingItem(
            id = ID_CHAT_PROVIDER,
            page = SettingsPage.ModelService,
            titleZh = "服务商",
            summaryZh = "DeepSeek、硅基流动、小米 MiMo 或自定义",
            keywords = listOf("服务商", "供应商", "接口", "deepseek", "硅基流动", "siliconflow", "mimo", "小米", "openai", "自定义", "provider"),
        ),
        SettingItem(
            id = ID_CHAT_BASE_URL,
            page = SettingsPage.ModelService,
            titleZh = "API 地址",
            summaryZh = "模型服务的接口地址",
            keywords = listOf("api 地址", "接口地址", "base url", "url", "endpoint", "地址"),
        ),
        SettingItem(
            id = ID_CHAT_API_KEY,
            page = SettingsPage.ModelService,
            titleZh = "API Key",
            summaryZh = "加密保存在本机",
            keywords = listOf("api key", "apikey", "密钥", "key", "token", "加密", "密文"),
        ),
        SettingItem(
            id = ID_CHAT_MODEL,
            page = SettingsPage.ModelService,
            titleZh = "主模型",
            summaryZh = "文字对话使用的模型",
            keywords = listOf("模型", "主模型", "AI", "模型名称", "model", "deepseek-chat", "deepseek-v3", "chat"),
        ),
        SettingItem(
            id = ID_CHAT_FETCH_MODELS,
            page = SettingsPage.ModelService,
            titleZh = "获取模型",
            summaryZh = "从服务商拉取可用模型列表",
            keywords = listOf("获取模型", "模型列表", "拉取模型", "可用模型", "选择模型", "models", "fetch", "list models"),
        ),
        SettingItem(
            id = ID_CHAT_VISION_REUSE,
            page = SettingsPage.ModelService,
            titleZh = "沿用主模型",
            summaryZh = "识图时沿用主模型",
            keywords = listOf("视图模型", "识图", "图片", "照片", "沿用", "主模型", "vision", "reuse"),
        ),
        SettingItem(
            id = ID_CHAT_VISION_MODEL,
            page = SettingsPage.ModelService,
            titleZh = "视图模型",
            summaryZh = "识图时使用的模型",
            keywords = listOf("视图模型", "视觉模型", "识图", "图片", "照片", "多模态", "vision", "vl", "multimodal"),
        ),
        SettingItem(
            id = ID_CHAT_WEB_SEARCH,
            page = SettingsPage.ModelService,
            titleZh = "联网搜索",
            summaryZh = "让 DeepSeek 按需搜索网页并附来源",
            keywords = listOf("联网", "联网搜索", "搜索", "网页", "上网", "来源", "引用", "deepseek-flash", "web search", "search", "web"),
        ),
        SettingItem(
            id = ID_CHAT_TEST,
            page = SettingsPage.ModelService,
            titleZh = "测试连接",
            summaryZh = "验证地址、Key 与模型",
            keywords = listOf("测试", "测试连接", "连通性", "连接", "test", "connection"),
        ),
        SettingItem(
            id = ID_CHAT_SEGMENT,
            page = SettingsPage.Chat,
            titleZh = "分段回复",
            summaryZh = "长回复分段逐条发送",
            keywords = listOf("分段", "分段回复", "分段发送", "拆分", "多条", "微信", "segment", "split"),
        ),
        SettingItem(
            id = ID_CHAT_SEND_ON_ENTER,
            page = SettingsPage.Chat,
            titleZh = "回车发送",
            summaryZh = "开启后回车发送，关闭时换行",
            keywords = listOf("回车", "回车发送", "发送", "换行", "输入", "键盘", "enter", "return", "send", "newline", "keyboard"),
        ),
        SettingItem(
            id = ID_CHAT_TIME_AWARENESS,
            page = SettingsPage.Chat,
            titleZh = "时间感知",
            summaryZh = "让 AI 知道当前时间",
            keywords = listOf("时间", "时间感知", "当前时间", "系统时间", "日期", "今天", "星期", "几点", "时钟", "time", "clock", "date"),
        ),
        SettingItem(
            id = ID_CHAT_STORAGE,
            page = SettingsPage.Chat,
            titleZh = "消息存储",
            summaryZh = "会话、消息与照片保存在本地",
            keywords = listOf("存储", "消息", "照片", "图片", "数据库", "持久化", "本地", "文件", "storage", "database"),
        ),

        // ---------- 主动消息 ----------
        SettingItem(
            id = ID_PROACTIVE_ENABLED,
            page = SettingsPage.Proactive,
            titleZh = "主动消息",
            summaryZh = "在随机时间主动发消息",
            keywords = listOf("主动", "主动消息", "开关", "proactive", "enabled"),
        ),
        SettingItem(
            id = ID_PROACTIVE_SESSIONS,
            page = SettingsPage.Proactive,
            titleZh = "发送会话",
            summaryZh = "选择哪些会话可以主动发消息",
            keywords = listOf("会话", "选择会话", "发送会话", "范围", "session", "target"),
        ),
        SettingItem(
            id = ID_PROACTIVE_FREQUENCY,
            page = SettingsPage.Proactive,
            titleZh = "发送频率",
            summaryZh = "随机间隔与每日上限",
            keywords = listOf("频率", "间隔", "随机", "每日上限", "低频", "适中", "活跃", "frequency", "interval", "limit"),
        ),
        SettingItem(
            id = ID_PROACTIVE_QUIET,
            page = SettingsPage.Proactive,
            titleZh = "免打扰时段",
            summaryZh = "这段时间不主动发送",
            keywords = listOf("免打扰", "夜间", "静音", "时段", "安静", "quiet", "night"),
        ),
        SettingItem(
            id = ID_PROACTIVE_NOTIFY,
            page = SettingsPage.Proactive,
            titleZh = "系统通知",
            summaryZh = "新消息到达时提醒",
            keywords = listOf("系统通知", "通知", "提醒", "notification", "notify"),
        ),
        SettingItem(
            id = ID_PROACTIVE_PERMISSION,
            page = SettingsPage.Proactive,
            titleZh = "通知权限",
            summaryZh = "允许发送系统通知",
            keywords = listOf("通知权限", "权限", "授权", "notification", "permission"),
        ),
        SettingItem(
            id = ID_PROACTIVE_BATTERY,
            page = SettingsPage.Proactive,
            titleZh = "后台运行",
            summaryZh = "避免系统限制后台发送",
            keywords = listOf("后台", "电池", "省电", "自启动", "运行", "battery", "background"),
        ),
        SettingItem(
            id = ID_PROACTIVE_TEST,
            page = SettingsPage.Proactive,
            titleZh = "立即试一次",
            summaryZh = "马上生成一条主动消息",
            keywords = listOf("测试", "立即", "试一次", "现在发送", "test", "run"),
        ),
        SettingItem(
            id = ID_PROACTIVE_LOGS,
            page = SettingsPage.Proactive,
            titleZh = "最近记录",
            summaryZh = "最近的发送结果",
            keywords = listOf("记录", "日志", "历史", "结果", "logs", "history"),
        ),

        // ---------- 实况通知 ----------
        SettingItem(
            id = ID_LIVE_ENABLED,
            page = SettingsPage.LiveNotification,
            titleZh = "AI 回复实况通知",
            summaryZh = "在状态栏与锁屏显示回复进度",
            keywords = listOf("实况", "实况通知", "实时更新", "通知", "进度", "开关", "live", "notification", "progress"),
        ),
        SettingItem(
            id = ID_LIVE_PERMISSION,
            page = SettingsPage.LiveNotification,
            titleZh = "通知权限",
            summaryZh = "允许发送系统通知",
            keywords = listOf("通知权限", "权限", "通知", "授权", "notification", "permission"),
        ),
        SettingItem(
            id = ID_LIVE_PROMOTION,
            page = SettingsPage.LiveNotification,
            titleZh = "实况通知权限",
            summaryZh = "允许系统置顶显示实况通知",
            keywords = listOf("实况通知权限", "实时更新", "置顶", "promotion", "promoted", "live updates"),
        ),
        SettingItem(
            id = ID_LIVE_TEST,
            page = SettingsPage.LiveNotification,
            titleZh = "测试实况通知",
            summaryZh = "发送演示通知",
            keywords = listOf("测试", "测试实况", "演示", "实时活动", "test", "demo"),
        ),

        // ---------- 应用详情 ----------
        SettingItem(
            id = ID_APP_VERSION,
            page = SettingsPage.AppDetail,
            titleZh = "版本",
            summaryZh = BuildConfig.VERSION_NAME,
            keywords = listOf("版本", "版本号", "build", "version"),
        ),
        SettingItem(
            id = ID_APP_PACKAGE,
            page = SettingsPage.AppDetail,
            titleZh = "包名",
            summaryZh = BuildConfig.APPLICATION_ID,
            keywords = listOf("包名", "应用 ID", "package", "applicationId"),
        ),
        SettingItem(
            id = ID_APP_BETA,
            page = SettingsPage.AppDetail,
            titleZh = "接受测试版",
            summaryZh = "开启后可接收测试版更新",
            keywords = listOf("测试版", "beta", "内测", "抢先", "测试", "更新通道", "accept beta"),
        ),
    )

    /**
     * 设置首页的分组顺序（HyperOS 风格：不同功能大类各自一张白卡，卡片之间留白、不显示分组标题）。
     * 分组顺序：账号资料 → AI 服务 → 对话体验 → 外观与提醒 → 问题反馈 → 关于（更新、应用详情）。
     */
    val sections: List<SettingsSection> = listOf(
        SettingsSection(itemIds = listOf(ID_PROFILE)),
        SettingsSection(itemIds = listOf(ID_MODEL_SERVICE, ID_MCP_SERVERS)),
        SettingsSection(itemIds = listOf(ID_ROLE_PROMPTS, ID_CHAT, ID_PROACTIVE)),
        SettingsSection(itemIds = listOf(ID_PERSONALIZATION, ID_LIVE_NOTIFICATION)),
        SettingsSection(itemIds = listOf(ID_FEEDBACK)),
        SettingsSection(itemIds = listOf(ID_UPDATE, ID_APP_DETAIL)),
    )

    private val byId: Map<String, SettingItem> = items.associateBy { it.id }

    fun item(id: String): SettingItem = byId.getValue(id)

    /** 某一页面内的设置项（按登记顺序），子页面的标题/说明据此渲染 */
    fun itemsOn(page: SettingsPage): List<SettingItem> = items.filter { it.page == page }

    /**
     * 全局搜索：支持空格分词（如「深色 主题」要求两个词都命中），
     * 按「标题精确 > 标题前缀 > 标题包含 > 关键词 > 说明 > 所属页面」打分排序。
     */
    fun search(query: String, context: Context): List<SettingItem> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        return items.mapIndexedNotNull { index, item ->
            val scores = tokens.map { scoreOf(context, it, item) }
            if (scores.any { it == 0 }) null else Triple(item, scores.sum(), index)
        }
            .sortedWith(compareByDescending<Triple<SettingItem, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }
    }

    private fun scoreOf(context: Context, token: String, item: SettingItem): Int {
        val title = tr(context, item.titleZh).lowercase()
        val summary = tr(context, item.summaryZh).lowercase()
        val pageTitle = tr(context, item.page.titleZh).lowercase()
        val keywords = item.keywords.map { it.lowercase() }
        return when {
            title == token -> 100
            title.startsWith(token) -> 80
            title.contains(token) -> 60
            keywords.any { it == token } -> 55
            keywords.any { it.contains(token) } -> 35
            summary.contains(token) -> 30
            pageTitle.contains(token) -> 12
            else -> 0
        }
    }
}

val SettingsPage.title: String
    @Composable get() = tr(titleZh)

val SettingsPage.subtitle: String
    @Composable get() = tr(subtitleZh)

val SettingItem.title: String
    @Composable get() = tr(titleZh)

val SettingItem.summary: String
    @Composable get() = tr(summaryZh)
