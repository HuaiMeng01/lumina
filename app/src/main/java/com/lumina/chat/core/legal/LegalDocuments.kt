package com.lumina.chat.core.legal

/** 法律文档章节（中文原文作为翻译 key，英文在 AppText 中查表） */
data class LegalSection(
    val title: String,
    val body: String,
)

/** 应用内展示的协议与隐私政策，内容与 Lumina 本地优先、无账号的实现保持一致 */
enum class LegalDocument(
    val title: String,
    val updatedAt: String,
    val sections: List<LegalSection>,
) {
    Terms(
        title = "Lumina 用户协议",
        updatedAt = "更新日期：2026 年 12 月 30 日",
        sections = listOf(
            LegalSection(
                title = "协议说明",
                body = "Lumina 是一款本地优先的 AI 聊天客户端。本协议说明你在使用 Lumina 时的权利与责任；继续使用即表示你同意本协议。",
            ),
            LegalSection(
                title = "服务说明",
                body = "Lumina 提供本地聊天界面、角色提示词、MCP 工具连接与应用更新等功能。AI 回复由你自行配置的模型服务生成，不代表 Lumina 的观点，也可能存在错误或遗漏，请自行判断并核实重要信息。",
            ),
            LegalSection(
                title = "使用规范",
                body = "你应遵守所在地区法律法规及所选模型服务的条款，不得利用 Lumina 生成、存储或传播违法内容。你需妥善保管自己的 API Key、设备与数据。",
            ),
            LegalSection(
                title = "第三方服务",
                body = "你选择的模型服务、MCP 服务器与其他第三方服务由相应提供方独立运营，其收费、可用性与数据处理受其各自条款约束。Lumina 仅按你的配置直接向相应服务发起请求。",
            ),
            LegalSection(
                title = "本地数据",
                body = "Lumina 不设账号，也不提供云同步。聊天记录、设置、角色提示词与图片保存在本机；卸载应用或清除应用数据会移除这些内容，且无法恢复。",
            ),
            LegalSection(
                title = "更新与开源",
                body = "应用内更新会从 Gitee Releases 获取版本信息与安装包。Lumina 使用开源组件，相关许可在「应用详情 → 开源协议」中列明。",
            ),
            LegalSection(
                title = "责任限制",
                body = "Lumina 按现状提供。因网络、第三方服务、设备故障或用户误操作造成的损失，Lumina 在法律允许的范围内不承担责任。本协议会随版本更新调整，并在应用内公布。",
            ),
        ),
    ),
    Privacy(
        title = "隐私政策",
        updatedAt = "更新日期：2026 年 12 月 29 日",
        sections = listOf(
            LegalSection(
                title = "概述",
                body = "Lumina 是一款本地优先的 AI 聊天客户端，不设账号体系，也不会上传或托管你的会话内容。本政策说明你在使用 Lumina 时，数据如何被保存、在什么情况下联网，以及你可以如何管理这些数据。",
            ),
            LegalSection(
                title = "本地保存的数据",
                body = "会话消息、角色提示词、应用设置与 MCP 服务器配置保存在设备本机；你发送的图片会先压缩，再保存到应用私有目录。卸载应用或清除应用数据会一并删除这些本地内容。Lumina 不提供云同步。",
            ),
            LegalSection(
                title = "API Key 与鉴权信息",
                body = "模型服务的 API Key 与 MCP 服务器的鉴权请求头，均通过 Android Keystore 的 AES-256-GCM 加密后保存在本机。密钥只用于向对应服务发起你所配置的请求，不会用于其他用途，也不会被发送给其他服务。",
            ),
            LegalSection(
                title = "网络请求",
                body = "仅在你主动使用对应功能时联网：向所选模型服务发送对话内容与上下文以生成回复；调用已启用的 MCP 服务器工具；检查更新时访问 Gitee Releases 获取版本信息与安装包。模型服务、MCP 服务器与 Gitee 对数据的处理受其各自隐私政策约束。",
            ),
            LegalSection(
                title = "权限说明",
                body = "网络权限用于模型对话、MCP 工具调用与版本检查；通知权限用于提醒 AI 回复进度与完成状态；安装未知应用权限仅在你确认应用内更新时由系统安装器使用；发送图片通过系统照片选择器进行，仅读取你本次选中的图片。",
            ),
            LegalSection(
                title = "你的选择",
                body = "你可以随时在应用内删除会话、修改或移除模型服务与 MCP 配置；也可以卸载应用或清除应用数据，以移除保存在本机的全部数据。清除应用数据会同时清空 Keystore 密钥，已加密保存的 API Key 与鉴权信息将无法恢复。",
            ),
            LegalSection(
                title = "政策更新",
                body = "本政策会随应用功能调整而更新，最新版本随应用发布并可在项目仓库查看。若后续版本引入云服务或新的数据用途，会在启用前以显著方式说明。",
            ),
        ),
    ),
}