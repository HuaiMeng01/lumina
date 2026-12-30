package com.lumina.chat.core.legal

/** 法律文档内容块：段落、强调提示、小标题与项目符号列表。 */
sealed interface LegalBlock {
    data class Paragraph(val text: String) : LegalBlock
    data class Callout(val text: String) : LegalBlock
    data class Subheading(val text: String) : LegalBlock
    data class Bullets(val items: List<String>) : LegalBlock
}

/** 法律文档章节（中文原文作为翻译 key，英文在 AppText 中查表）。 */
data class LegalSection(
    val title: String,
    val blocks: List<LegalBlock>,
)

/** 单篇法律文档：页面大标题、副标题、日期 / 许可说明行与分节内容。 */
data class LegalArticle(
    val title: String,
    val subtitle: String,
    val metaLines: List<String>,
    val sections: List<LegalSection>,
)

/** 应用内展示的协议、隐私政策与开源协议，内容与 Lumina 本地优先、无账号的实现保持一致。 */
enum class LegalDocument(val article: LegalArticle) {
    Terms(
        article = LegalArticle(
            title = "用户协议",
            subtitle = "Lumina 用户协议",
            metaLines = listOf(
                "生效日期：2026 年 12 月 30 日",
                "更新日期：2026 年 12 月 30 日",
            ),
            sections = listOf(
                LegalSection(
                    title = "一、协议说明与接受",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "感谢你使用 Lumina（以下简称「本应用」）。本协议是你与本应用开发者之间就下载、安装和使用 Lumina 达成的约定。开始使用或继续使用本应用，即表示你已阅读并同意本协议的全部内容；如不同意，请停止使用并卸载本应用。",
                        ),
                        LegalBlock.Callout(
                            "特别说明：Lumina 是一款本地优先的 AI 聊天客户端。AI 回复由你自行配置的模型服务生成，不代表开发者观点，也可能存在错误或遗漏，请自行判断并核实重要信息。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "二、服务内容",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 提供本地聊天界面、角色提示词、会话长期记忆、OpenAI 兼容模型接入、MCP 工具调用、实况通知、主动消息与应用内更新等功能。",
                        ),
                        LegalBlock.Bullets(
                            listOf(
                                "本地聊天：会话与消息保存在设备本机，支持微信式分段回复、时间感知、消息搜索与图片对话。",
                                "模型接入：内置 DeepSeek、硅基流动、小米 MiMo 与自定义 OpenAI 兼容网关，API Key 加密保存在本机。",
                                "扩展能力：支持连接你可控的 Streamable HTTP MCP 服务器，以及按需开启的实况通知与主动消息。",
                            ),
                        ),
                        LegalBlock.Paragraph(
                            "我们会随版本迭代调整或增减功能，具体能力以你实际安装的应用版本为准。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "三、使用规范",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "你应遵守所在地区法律法规以及所选模型服务的条款，不得利用 Lumina 生成、存储或传播违法和不良信息，不得侵犯他人合法权益。",
                        ),
                        LegalBlock.Bullets(
                            listOf(
                                "妥善保管自己的 API Key、设备与本地数据，因设备丢失、未设锁屏或误操作造成的损失由你自行承担。",
                                "不得利用 MCP 工具或第三方服务从事未经授权的访问、攻击、数据窃取或其他违法活动。",
                                "不得移除或伪造版权声明，不得以误导方式使用 Lumina 名称、图标或原作者名义为修改版背书。",
                            ),
                        ),
                    ),
                ),
                LegalSection(
                    title = "四、第三方服务与费用",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "你选择的模型服务、MCP 服务器与其他第三方服务由相应提供方独立运营，其收费、可用性与数据处理受其各自条款与隐私政策约束。Lumina 仅按你的配置直接向相应服务发起请求，不对第三方服务的中断、限流、涨价或数据行为负责。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "五、本地数据与备份",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 不设账号，也不提供云同步。聊天记录、设置、角色提示词、图片与加密后的 API Key 保存在本机；卸载应用或清除应用数据会移除这些内容，且无法恢复。建议你在重要数据发生变化前自行做好备份。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "六、应用更新与开源",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "应用内更新会从 Gitee Releases 获取版本信息与安装包，安装前请确认来源可信。Lumina 自身基于 Apache License 2.0 开源，你可以在「应用详情 → 开源协议」查看许可说明；第三方组件许可见「应用详情 → 开源许可」。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "七、免责声明与责任限制",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 按“现状”提供，不附带任何明示或暗示的担保。AI 生成内容仅供参考，不应作为医疗、法律、金融等专业建议；因网络、第三方服务、设备故障、模型输出或用户误操作造成的损失，开发者在法律允许的范围内不承担责任。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "八、协议变更与联系方式",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "本协议会随版本更新调整，并在应用内公布最新版本；重大变更会以显著方式提示。协议更新后你继续使用 Lumina，即视为接受更新后的内容。",
                        ),
                        LegalBlock.Paragraph(
                            "如对本协议有任何疑问或建议，可以通过项目仓库 Issues 与我们联系（Gitee：gitee.com/huaimenga/lumina，GitHub：github.com/HuaiMeng01/lumina）。",
                        ),
                    ),
                ),
            ),
        ),
    ),
    Privacy(
        article = LegalArticle(
            title = "隐私政策",
            subtitle = "Lumina 隐私政策",
            metaLines = listOf(
                "生效日期：2026 年 12 月 30 日",
                "更新日期：2026 年 12 月 30 日",
            ),
            sections = listOf(
                LegalSection(
                    title = "一、引言与适用范围",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "感谢你使用 Lumina（以下简称「本应用」）。我们深知个人信息对你的重要性，并按照《中华人民共和国个人信息保护法》《中华人民共和国网络安全法》等法律法规的要求，遵循合法、正当、必要和诚信原则处理你的信息。",
                        ),
                        LegalBlock.Paragraph(
                            "本政策适用于你在 Android 设备上下载、安装和使用 Lumina 的全部场景，用以说明本应用会保存哪些信息、在什么情况下联网，以及你如何管理这些数据。",
                        ),
                        LegalBlock.Callout(
                            "特别说明：Lumina 是一款本地优先的 AI 聊天客户端。聊天记录、角色提示词、外观设置与 MCP 配置等核心数据默认仅保存在你的设备本地；本应用没有账号体系，不要求注册或登录，也不会收集可单独识别你身份的信息。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "二、开发者信息与联系方式",
                    blocks = listOf(
                        LegalBlock.Bullets(
                            listOf(
                                "应用名称：Lumina",
                                "应用包名：com.lumina.chat",
                                "开发者：HuaiMeng01（Gitee：huaimenga）",
                                "联系方式：请通过项目仓库 Issues 反馈（Gitee：gitee.com/huaimenga/lumina，GitHub：github.com/HuaiMeng01/lumina）",
                            ),
                        ),
                    ),
                ),
                LegalSection(
                    title = "三、本地保存的信息",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "为了提供聊天与管理功能，以下信息会保存在你的设备本机或应用私有目录：",
                        ),
                        LegalBlock.Bullets(
                            listOf(
                                "会话内容：你与 AI 的聊天记录、会话标题、时间与未读数，保存在应用私有 JSON 文件中。",
                                "角色与设置：角色提示词、个人资料、外观与对话设置、主动消息设置及 MCP 服务器配置。",
                                "图片：你发送或选择的图片会先压缩，再保存到应用私有目录。",
                                "密钥与凭据：模型服务 API Key 与 MCP 鉴权请求头经 Android Keystore 的 AES-256-GCM 加密后保存，明文不会落盘。",
                            ),
                        ),
                        LegalBlock.Paragraph(
                            "Lumina 自身不提供云同步，也不会将上述内容上传至开发者服务器；你主动使用对话、MCP 等功能时的联网行为见下一节。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "四、联网请求与第三方服务",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 仅在你主动使用对应功能时联网，请求会由你的设备直接发往你配置或选择的服务：",
                        ),
                        LegalBlock.Bullets(
                            listOf(
                                "模型服务：向你配置的 OpenAI 兼容服务发送对话内容与上下文，以生成 AI 回复。",
                                "MCP 工具：调用你已启用的 MCP 服务器，以执行你让 AI 使用的工具。",
                                "应用更新：访问 Gitee Releases 获取版本信息与安装包。",
                            ),
                        ),
                        LegalBlock.Callout(
                            "模型服务、MCP 服务器与 Gitee 均由相应提供方独立运营，其对数据的处理受各自隐私政策约束。Lumina 不接入第三方广告、商业统计或崩溃采集 SDK。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "五、权限说明",
                    blocks = listOf(
                        LegalBlock.Bullets(
                            listOf(
                                "网络权限：用于模型对话、MCP 工具调用与应用更新检查。",
                                "通知权限：用于提醒 AI 回复进度、完成状态与主动消息；Android 16 及以上可按系统能力展示实况通知。",
                                "安装未知应用权限：仅在你确认应用内更新时，交给系统安装器使用。",
                                "照片访问：通过系统照片选择器读取你本次选中的图片，不会遍历你的相册。",
                            ),
                        ),
                    ),
                ),
                LegalSection(
                    title = "六、你的选择与数据删除",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "你可以在应用内随时删除会话、清空对话、修改或移除角色提示词、模型服务与 MCP 配置，也可以在系统设置中关闭通知等权限。",
                        ),
                        LegalBlock.Paragraph(
                            "你也可以通过卸载应用或在系统设置中清除应用数据，移除保存在本机的全部数据。清除应用数据会同时清空 Keystore 密钥，已加密保存的 API Key 与鉴权信息将无法恢复。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "七、未成年人保护",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 是一款通用 AI 聊天工具，不面向未成年人单独设计。若你是未成年人，请在监护人指导与同意下使用，并避免向 AI 或第三方模型服务提交个人敏感信息。",
                        ),
                    ),
                ),
                LegalSection(
                    title = "八、政策更新与联系我们",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "本政策会随应用功能调整而更新，最新版本随应用发布并在应用内展示。若后续版本引入云服务或新的数据用途，我们会在启用前以显著方式说明。",
                        ),
                        LegalBlock.Paragraph(
                            "如对本政策有任何疑问或建议，可以通过项目仓库 Issues 与我们联系（Gitee：gitee.com/huaimenga/lumina，GitHub：github.com/HuaiMeng01/lumina）。",
                        ),
                    ),
                ),
            ),
        ),
    ),
    ApacheLicense(
        article = LegalArticle(
            title = "开源协议",
            subtitle = "Lumina 开源协议",
            metaLines = listOf(
                "Apache License 2.0 (Apache-2.0)",
                "本项目源代码完全公开，欢迎阅读、学习与二次开发。",
            ),
            sections = listOf(
                LegalSection(
                    title = "一、开源协议摘要",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "Lumina 采用 Apache License 2.0（Apache-2.0）开源。你可以自由使用、学习、修改和分发本项目，也可以用于商业目的；在分发原版或修改版时，需要保留版权与许可声明，并说明你做出的修改。",
                        ),
                        LegalBlock.Callout(
                            "Apache-2.0 与 GPL / AGPL 的区别：Apache-2.0 是宽松型许可，不要求你公开修改后的源代码，也不要求通过网络向用户提供源码；它更关注保留版权声明、附带许可证文本、注明修改，以及避免商标误导。",
                        ),
                        LegalBlock.Subheading("你可以做什么"),
                        LegalBlock.Bullets(
                            listOf(
                                "自由使用：个人学习、日常使用、多设备安装，无需申请授权。",
                                "研究源码：项目源代码完全公开，可以自由查看、阅读与理解实现方式。",
                                "修改与再创作：可以 fork 并修改代码，用于个人或商业项目。",
                                "二次分发与商用：可以重新发布原版或修改版，也可以收费销售或提供收费服务。",
                            ),
                        ),
                    ),
                ),
                LegalSection(
                    title = "二、你需要遵守什么",
                    blocks = listOf(
                        LegalBlock.Bullets(
                            listOf(
                                "保留声明：分发时保留版权声明、Apache License 2.0 文本及相关 NOTICE 声明（如有）。",
                                "注明修改：修改过源代码时，需要在修改文件中附上简要说明，标明你做过改动。",
                                "附带许可：向他人分发本应用或衍生作品时，需同时附带 Apache License 2.0 完整文本。",
                                "避免误导：不得以 Lumina 或原作者名义为你的修改版背书，也不得使用 Lumina 名称或图标造成来源混淆。",
                            ),
                        ),
                    ),
                ),
                LegalSection(
                    title = "三、关于保证与责任",
                    blocks = listOf(
                        LegalBlock.Paragraph(
                            "本项目按“现状”提供，不附带任何明示或暗示的担保，包括但不限于适销性、特定用途适用性和非侵权保证。因使用或无法使用本项目造成的任何直接或间接损失，作者或版权持有人不承担责任。",
                        ),
                        LegalBlock.Paragraph(
                            "以上内容为便于阅读的摘要，完整条款以 Apache License 2.0 原文为准，你可以通过下方入口查看许可全文。",
                        ),
                    ),
                ),
            ),
        ),
    ),
    ;

    val title: String get() = article.title
    val subtitle: String get() = article.subtitle
    val metaLines: List<String> get() = article.metaLines
    val sections: List<LegalSection> get() = article.sections
}
