import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    FileInputStream(keystorePropertiesFile).use(keystoreProperties::load)
}

android {
    namespace = "com.lumina.chat"
    // Compose 1.13 的 AAR metadata 要求 minCompileMinorSdk=1（至少 37.1）
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.lumina.chat"
        // miuix-blur 的 AAR 声明 minSdk 33（AGSL 渐进模糊依赖 API 33 RuntimeShader）
        minSdk = 33
        targetSdk = 35
        versionCode = 11
        versionName = "1.1.5-02b"
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(enforcedPlatform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    // Miuix：ui 提供主题与基础组件，glass 提供 OS4 玻璃材质与玻璃组件
    implementation(libs.miuix.ui)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.icons)

    // SoftGlass：搜索框的柔光玻璃折射与边光（采样层由 designsystem 封装）
    implementation(libs.softglass)

    // OpenAI 兼容接口：SSE 流式请求 / 取消 / 测试连接
    implementation(libs.okhttp)

    // 主动消息：WorkManager 链式单次任务，后台定时执行但不占用前台服务
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}

tasks.named("check") {
    dependsOn(rootProject.tasks.named("checkUiConstraints"))
}