package com.lumina.chat.data

import android.content.Context
import com.lumina.chat.data.feedback.DevelopmentProgressRepository
import com.lumina.chat.data.mcp.McpClientManager
import com.lumina.chat.data.mcp.McpServerRepository
import com.lumina.chat.data.proactive.ProactiveMessageRepository
import com.lumina.chat.data.proactive.ProactiveNotifier
import com.lumina.chat.data.proactive.ProactiveRunner
import com.lumina.chat.data.proactive.ProactiveScheduler
import com.lumina.chat.data.update.UpdateManager

/**
 * 极简手动依赖图。
 * 框架阶段不引 DI 框架；后续换 Hilt / Koin 时，替换这里对 UI 的暴露即可。
 *
 * 需要 Context 的仓库由 [MainActivity][com.lumina.chat.MainActivity] 在 `onCreate` 里调用 [init] 注入。
 */
object AppGraph {
    @Volatile
    private var _appContext: Context? = null
    @Volatile
    private var _onboardingRepository: OnboardingRepository? = null
    @Volatile
    private var _profileRepository: UserProfileRepository? = null
    @Volatile
    private var _searchHistoryRepository: SearchHistoryRepository? = null
    @Volatile
    private var _appearanceRepository: AppearanceRepository? = null
    @Volatile
    private var _chatRepository: ChatRepository? = null
    @Volatile
    private var _aiSettingsRepository: AiSettingsRepository? = null
    @Volatile
    private var _rolePromptRepository: RolePromptRepository? = null
    @Volatile
    private var _mcpServerRepository: McpServerRepository? = null
    @Volatile
    private var _mcpClientManager: McpClientManager? = null
    @Volatile
    private var _liveNotificationController: LiveNotificationController? = null
    @Volatile
    private var _proactiveRepository: ProactiveMessageRepository? = null
    @Volatile
    private var _proactiveNotifier: ProactiveNotifier? = null
    @Volatile
    private var _proactiveScheduler: ProactiveScheduler? = null
    @Volatile
    private var _proactiveRunner: ProactiveRunner? = null
    @Volatile
    private var _updateManager: UpdateManager? = null
    @Volatile
    private var _developmentProgressRepository: DevelopmentProgressRepository? = null
    @Volatile
    private var _appForeground: Boolean = false

    val appContext: Context
        get() = checkNotNull(_appContext) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    fun appContextOrNull(): Context? = _appContext

    val onboardingRepository: OnboardingRepository
        get() = checkNotNull(_onboardingRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val profileRepository: UserProfileRepository
        get() = checkNotNull(_profileRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val searchHistoryRepository: SearchHistoryRepository
        get() = checkNotNull(_searchHistoryRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val appearanceRepository: AppearanceRepository
        get() = checkNotNull(_appearanceRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val chatRepository: ChatRepository
        get() = checkNotNull(_chatRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val aiSettingsRepository: AiSettingsRepository
        get() = checkNotNull(_aiSettingsRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val rolePromptRepository: RolePromptRepository
        get() = checkNotNull(_rolePromptRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val mcpServerRepository: McpServerRepository
        get() = checkNotNull(_mcpServerRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val mcpClientManager: McpClientManager
        get() = checkNotNull(_mcpClientManager) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val liveNotificationController: LiveNotificationController
        get() = checkNotNull(_liveNotificationController) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val proactiveRepository: ProactiveMessageRepository
        get() = checkNotNull(_proactiveRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val proactiveNotifier: ProactiveNotifier
        get() = checkNotNull(_proactiveNotifier) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val proactiveScheduler: ProactiveScheduler
        get() = checkNotNull(_proactiveScheduler) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val proactiveRunner: ProactiveRunner
        get() = checkNotNull(_proactiveRunner) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val updateManager: UpdateManager
        get() = checkNotNull(_updateManager) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val developmentProgressRepository: DevelopmentProgressRepository
        get() = checkNotNull(_developmentProgressRepository) { "AppGraph 尚未初始化：请先调用 AppGraph.init(context)" }

    val aiService: AiService by lazy { OpenAiCompatibleService() }

    val chatEngine: ChatEngine by lazy {
        ChatEngine(
            repository = chatRepository,
            settingsRepository = aiSettingsRepository,
            aiService = aiService,
            profileRepository = profileRepository,
            mcpClientManager = mcpClientManager,
            onUserMessage = { sessionId -> _proactiveRepository?.resetUnanswered(sessionId) },
        )
    }

    /** 仅由唯一 Activity 的 onResume / onPause 维护，用于决定生成结束后是否发「回复完成」通知 */
    fun isAppInForeground(): Boolean = _appForeground

    fun setAppForeground(foreground: Boolean) {
        if (_appForeground == foreground) return
        _appForeground = foreground
        if (foreground) {
            _liveNotificationController?.onAppForeground()
        }
    }

    @Synchronized
    fun init(context: Context) {
        val appContext = context.applicationContext
        _appContext = appContext
        // 必须最先初始化：此时磁盘上尚未产生新版本的其他配置，才能准确判断是否为老用户
        if (_onboardingRepository == null) {
            _onboardingRepository = OnboardingRepository(appContext)
        }
        if (_profileRepository == null) {
            _profileRepository = UserProfileRepository(appContext)
        }
        if (_searchHistoryRepository == null) {
            _searchHistoryRepository = SearchHistoryRepository(appContext)
        }
        if (_appearanceRepository == null) {
            _appearanceRepository = AppearanceRepository(appContext)
        }
        if (_chatRepository == null) {
            _chatRepository = FileChatRepository(appContext)
        }
        if (_aiSettingsRepository == null) {
            _aiSettingsRepository = AiSettingsRepository(appContext)
        }
        if (_rolePromptRepository == null) {
            _rolePromptRepository = RolePromptRepository(appContext)
        }
        if (_mcpServerRepository == null) {
            _mcpServerRepository = McpServerRepository(appContext)
        }
        if (_mcpClientManager == null) {
            _mcpClientManager = McpClientManager(mcpServerRepository)
        }
        if (_proactiveRepository == null) {
            _proactiveRepository = ProactiveMessageRepository(appContext)
        }
        if (_proactiveNotifier == null) {
            _proactiveNotifier = ProactiveNotifier(appContext)
        }
        if (_liveNotificationController == null) {
            _liveNotificationController = LiveNotificationController(
                context = appContext,
                repository = chatRepository,
                chatEngine = chatEngine,
                isAppInForeground = ::isAppInForeground,
            )
        }
        if (_proactiveScheduler == null) {
            _proactiveScheduler = ProactiveScheduler(
                context = appContext,
                repository = proactiveRepository,
                sessionsProvider = { chatRepository.sessions.value },
            )
        }
        if (_proactiveRunner == null) {
            _proactiveRunner = ProactiveRunner(
                proactiveRepository = proactiveRepository,
                chatRepository = chatRepository,
                chatEngine = chatEngine,
                aiSettingsRepository = aiSettingsRepository,
                notifier = proactiveNotifier,
                isAppInForeground = ::isAppInForeground,
            )
        }
        if (_updateManager == null) {
            _updateManager = UpdateManager(appContext)
        }
        if (_developmentProgressRepository == null) {
            _developmentProgressRepository = DevelopmentProgressRepository(appContext)
        }
    }
}