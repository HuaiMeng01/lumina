package com.lumina.chat.core.designsystem.feedback

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 应用内触感反馈封装。
 *
 * 统一在「点击 / 开关切换 / 底栏滑动」三类交互处触发，并由「应用个性化 › 触感反馈」总开关控制；
 * 使用 View.performHapticFeedback 走系统触感通道，系统关闭触感反馈时自动静默。
 */
interface LuminaHaptics {
    /** 普通点击（按钮、列表行、卡片、图标按钮） */
    fun click()

    /** 开关 / 选中项切换 */
    fun toggle()

    /** 底栏滑动跨过导航项时的轻刻度反馈 */
    fun swipeTick()

    /** 长按（聊天气泡复制等） */
    fun longPress()
}

object NoLuminaHaptics : LuminaHaptics {
    override fun click() = Unit
    override fun toggle() = Unit
    override fun swipeTick() = Unit
    override fun longPress() = Unit
}

@Stable
class ViewLuminaHaptics(
    private val view: View,
    private val isEnabled: () -> Boolean,
) : LuminaHaptics {

    override fun click() = perform(HapticFeedbackConstants.VIRTUAL_KEY)

    override fun toggle() = perform(HapticFeedbackConstants.CONFIRM)

    override fun swipeTick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    override fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)

    private fun perform(constant: Int) {
        if (isEnabled()) {
            view.performHapticFeedback(constant)
        }
    }
}

val LocalLuminaHaptics = staticCompositionLocalOf<LuminaHaptics> { NoLuminaHaptics }