package com.lumina.chat.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.lumina.chat.core.i18n.tr
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.GlassStyles

/**
 * 材质风格（对齐 HyperOS 显示与亮度里的「材质风格」）。
 *
 * 两套风格都只用 Miuix 的 [GlassMaterial] / [GlassStyle] 积木组合：
 * - [SoftGlass] 柔光玻璃：Miuix 预置的薄玻璃材质（PuredThinGlass）+ 中号折射玻璃样式；
 * - [SoftFrost] 轻柔透砂：更高模糊半径的磨砂材质（40dp）+ 低折射、高模糊的玻璃样式。
 */
enum class MaterialStyle(val labelZh: String) {
    SoftGlass("柔光玻璃"),
    SoftFrost("轻柔透砂"),
}

val MaterialStyle.label: String
    @Composable get() = tr(labelZh)

/**
 * 全局玻璃渲染配置。
 *
 * [advanced] 为 false 时表示「高级材质」关闭：所有玻璃表面不采样 backdrop，
 * 退化为 Miuix 组件的纯色 fallback；开启时按 [materialStyle] 应用对应材质与玻璃样式。
 */
@Immutable
data class LuminaGlassSpec(
    val advanced: Boolean,
    val isDark: Boolean,
    val materialStyle: MaterialStyle,
    val style: GlassStyle,
    val material: GlassMaterial,
    val stroke: EdgeStroke?,
)

/**
 * 由主题状态与深浅色推导当前全局玻璃配置。
 * 样式与材质优先复用 Miuix 的 [GlassStyles] / [GlassMaterials] 预置值。
 */
fun buildLuminaGlassSpec(
    isDark: Boolean,
    advanced: Boolean,
    materialStyle: MaterialStyle,
): LuminaGlassSpec {
    val style: GlassStyle
    val material: GlassMaterial
    when (materialStyle) {
        MaterialStyle.SoftGlass -> {
            style = if (isDark) {
                GlassStyles.CommonMediumRegularDark
            } else {
                GlassStyles.CommonMediumRegularLowLight
            }
            material = GlassMaterials.puredThinGlass(isDark)
        }

        MaterialStyle.SoftFrost -> {
            style = if (isDark) {
                GlassStyles.CommonMediumThinHigh
            } else {
                GlassStyles.CommonMediumThinLow
            }
            material = GlassMaterial(
                blurRadius = 40.dp,
                first = GlassColorLayer(
                    if (isDark) Color(0x33000000) else Color(0x0F000000),
                    GlassColorBlendMode.PlusDarker,
                ),
                second = GlassColorLayer(
                    if (isDark) Color(0x996E6E6E) else Color(0xB8FFFFFF),
                    GlassColorBlendMode.SoftLight,
                ),
                third = GlassColorLayer(
                    if (isDark) Color(0x99262626) else Color(0x99F1F3F6),
                    if (isDark) GlassColorBlendMode.SrcOver else GlassColorBlendMode.HardLight,
                ),
            )
        }
    }
    return LuminaGlassSpec(
        advanced = advanced,
        isDark = isDark,
        materialStyle = materialStyle,
        style = style,
        material = material,
        stroke = GlassEdgeStrokes.forTheme(isDark),
    )
}

val LocalLuminaGlassSpec = staticCompositionLocalOf {
    LuminaGlassSpec(
        advanced = true,
        isDark = false,
        materialStyle = MaterialStyle.SoftGlass,
        style = GlassStyles.CommonMediumRegularLowLight,
        material = GlassMaterials.PuredThinGlassLight,
        stroke = GlassEdgeStrokes.forTheme(false),
    )
}