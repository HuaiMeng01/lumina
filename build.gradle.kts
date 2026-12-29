plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

/**
 * Lumina UI 约束检查（规范落地，不靠自觉）。
 *
 * 规则与 docs/UI_SPEC.md 一一对应：
 * 1. 只用 Miuix，不引入 material2 / material3；
 * 2. 弹窗、提示一律走 Miuix 的 Overlay* / GlassDialog / Snackbar，不用系统 Dialog / Toast / PopupWindow；
 * 3. feature 层不写死颜色值（Color(0x...)），颜色一律取 MiuixTheme.colorScheme；
 * 4. feature 层不直接摸 miuix-blur 的 backdrop 原语，玻璃壳由 core.designsystem 提供；
 * 5. feature 层不自定义字号 / 字重，统一使用 MiuixTheme.textStyles（高亮用主色/浅底）；
 * 6. Gradle 依赖不引入 material2 / material3。
 *
 * 任何机器执行 `gradlew checkUiConstraints` 即可校验；它同时挂在 `check` 上。
 */
val forbiddenPatterns = mapOf(
    "androidx.compose.material3" to "禁止 material3，请使用 top.yukonga.miuix.kmp.basic / glass 组件",
    "androidx.compose.material." to "禁止 material2，请使用 top.yukonga.miuix.kmp.basic",
    "androidx.compose.material.icons" to "禁止 material-icons，请使用 MiuixIcons（top.yukonga.miuix.kmp.icon）",
    "android.widget.Toast" to "禁止系统 Toast，请使用 Miuix Snackbar（SnackbarHostState）",
    "android.app.AlertDialog" to "禁止 AlertDialog，请使用 GlassDialog / OverlayDialog",
    "android.app.Dialog" to "禁止系统 Dialog，请使用 GlassDialog / OverlayBottomSheet",
    "androidx.compose.ui.window.Dialog" to "禁止 Compose Dialog，请使用 GlassDialog / OverlayDialog",
    "android.widget.PopupWindow" to "禁止 PopupWindow，请使用 Miuix OverlayListPopup",
)

val designSystemPath = "app/src/main/java/com/lumina/chat/core/designsystem/"

tasks.register("checkUiConstraints") {
    group = "verification"
    description = "校验 Lumina UI 规范（Miuix only / 无硬编码颜色 / 玻璃封装边界）"

    val projectRoot = rootProject.projectDir

    doLast {
        val offenders = mutableListOf<String>()
        val commentRegex = Regex("""/\*[\s\S]*?\*/|//[^\n]*""")
        val appGradle = projectRoot.resolve("app/build.gradle.kts")
        if (appGradle.exists()) {
            val deps = appGradle.readText().replace(commentRegex, "")
            if (deps.contains("androidx.compose.material")) {
                offenders += "app/build.gradle.kts: 禁止引入 Compose Material 依赖，请使用 Miuix"
            }
        }
        projectRoot.resolve("app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relative = file.relativeTo(projectRoot).invariantSeparatorsPath
                val text = file.readText()
                val code = text.replace(commentRegex, "")
                forbiddenPatterns.forEach { (pattern, hint) ->
                    if (code.contains(pattern)) offenders += "$relative: 出现 `$pattern` —— $hint"
                }
                if ("/feature/" in relative) {
                    if (Regex("""Color\(0x[0-9A-Fa-f]+\)""").containsMatchIn(code)) {
                        offenders += "$relative: feature 层禁止硬编码颜色（Color(0x...)），请取 MiuixTheme.colorScheme 或 LuminaTokens"
                    }
                    if (Regex("""\bFontWeight\.|\bfontSize\s*=""").containsMatchIn(code)) {
                        offenders += "$relative: feature 层禁止自定义 fontSize / fontWeight，请使用 MiuixTheme.textStyles（高亮用主色或浅底）"
                    }
                    // 背板的创建（rememberLayerBackdrop）与录制（layerBackdrop）只允许出现在：
                    // core.designsystem（GlassPage 负责录制页面内容）与 feature.home（外壳为每个页面创建背板）。
                    // 其它 feature 只能接收已注入的 LayerBackdrop 类型并透传给玻璃封装组件。
                    if ("rememberLayerBackdrop" in code || "layerBackdrop(" in code) {
                        if ("/feature/home/" !in relative) {
                            offenders += "$relative: feature 层禁止自行创建 / 录制背板（backdrop），请使用 GlassPage 或由外壳注入"
                        }
                    }
                }
                if ("/core/designsystem/" !in "/$relative" && ".glass." in code) {
                    offenders += "$relative: 玻璃组件只能经 core.designsystem 的封装使用（GlassPage / GlassBar / GlassCard 等）"
                }
            }

        if (offenders.isNotEmpty()) {
            throw GradleException(
                "UI 约束检查未通过（${offenders.size} 处）：\n" + offenders.joinToString("\n"),
            )
        }
        println("checkUiConstraints: 通过")
    }
}

tasks.register("checkAll") {
    group = "verification"
    dependsOn("checkUiConstraints")
}