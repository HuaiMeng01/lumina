package com.lumina.chat.core.designsystem.token

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Lumina 设计令牌（Design Tokens）。
 *
 * 规范：feature 层只允许引用这里定义的尺寸 / 圆角 / 动效时长，
 * 不允许在业务代码里散落魔法数字（例外：单处一次性的偏移量）。
 * 颜色不在这里定义——颜色一律取 [top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme]。
 */
object LuminaTokens {

    /** 间距梯度，只取这 6 档 + page */
    object Spacing {
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp

        /** 页面左右安全边距 */
        val page = 16.dp

        /** 卡片内边距 */
        val card = 16.dp
    }

    /** 圆角梯度：内容卡片 ≤ 玻璃圆角，保持层级 */
    object Radius {
        val chip = 12.dp
        val segment = 16.dp
        val card = 22.dp
        val input = 28.dp
        val sheet = 28.dp
    }

    /** 关键尺寸 */
    object Size {
        /** 顶部滑动分段选择器总高度 */
        val SegmentedHeight = 46.dp

        /** 分段选择器外框与内容之间的内边距 */
        val SegmentedInset = 4.dp

        /** 顶栏收起态占位高度（状态栏以下） */
        val TopBarCollapsed = 64.dp

        /** 顶栏大标题展开时额外占用的高度 */
        val TopBarLargeExtra = 56.dp

        /** 底部玻璃导航胶囊高度（与 GlassNavigationBarDefaults.Height 一致） */
        val NavBarHeight = 54.dp

        /** 导航胶囊距屏幕左右边距 */
        val NavBarHorizontal = 20.dp

        /** 导航胶囊距底部安全区的高度 */
        val NavBarBottomGap = 10.dp

        /** 页面内容避让底部导航的额外留白 */
        val NavClearance = 12.dp

        /** 会话头像 */
        val Avatar = 46.dp

        /** 个人资料页头像 */
        val AvatarProfile = 52.dp

        /** 列表行内小头像 / 图标 */
        val AvatarSmall = 40.dp

        /** 列表箭头尺寸 */
        val Chevron = 18.dp

        /** 列表卡片上的紧凑操作按钮 */
        val IconButtonCompact = 36.dp

        /** 搜索框关闭按钮 */
        val CloseButton = 44.dp

        /** 搜索输入框高度 */
        val SearchFieldHeight = 48.dp

        /** 未读红点 */
        val UnreadDot = 8.dp

        /** 消息卡片为右侧更多按钮预留的额外内边距 */
        val CardActionInset = 34.dp

        /** 底部输入条高度（估算，用于列表避让） */
        val InputBar = 60.dp

        /** 列表项之间的垂直间距 */
        val ListGap = 12.dp

        /** 聊天气泡最大宽度占比 */
        const val BubbleMaxWidthFraction = 0.78f
    }

    /** 动效时长（毫秒）与缓动约定 */
    object Motion {
        const val Fast = 160
        const val Medium = 240
        const val Slow = 360
        const val Ambient = 24_000

        /** 应用详情极光色板在暖色与冷色之间往返的半周期 */
        const val AuroraColor = 6_000

        /** 应用详情极光色团沿椭圆轨迹漂移的半周期 */
        const val AuroraDrift = 12_000
    }

    /** 透明度约定：卡片与气泡用实色表面，对齐 HyperOS 的白卡 / 深灰卡观感 */
    object Alpha {
        /** 内容卡片底色透明度 */
        const val CardSurface = 1.0f

        /** 极光背景上的半透明卡片 */
        const val FrostedCard = 0.72f

        /** 用户气泡 */
        const val UserBubble = 1.0f

        /** AI 气泡 */
        const val AssistantBubble = 1.0f
    }

    /**
     * 设置行图标底板的点缀色（HyperOS 风格的彩色圆角方块）。
     * 只允许 designsystem 组件与图标令牌使用，feature 层引用这里的命名常量。
     */
    object Tint {
        val Blue = Color(0xFF3482FF)
        val Purple = Color(0xFF8E6BFF)
        val Green = Color(0xFF2CB34A)
        val Orange = Color(0xFFFF9F0A)
        val Red = Color(0xFFFF453A)
        val Teal = Color(0xFF16B8C8)
        val Gray = Color(0xFF8E939B)
    }
}