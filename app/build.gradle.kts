import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    // r543：截图回归（recordRoborazziDebug / compareRoborazziDebug）
    alias(libs.plugins.roborazzi)
    id("io.gitlab.arturbosch.detekt")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=coil.annotation.ExperimentalCoilApi"
        )
    }
}

android {
    namespace = "com.tabula.v3"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.liangqing.photos"
        minSdk = 31
        targetSdk = 36
        versionCode = 775
        versionName = "0.62.87-liangqing"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // r544：只打 64 位。r907：ABI 拆分到各 buildType —— release 只要 arm64（真机），
        // debug 保留 x86_64（模拟器）。x86_64 那 23.77 MB 对真机出货包是纯浪费。
        // 起因：ML Kit 中文 OCR 的 native 库按 ABI 各带一份，四个 ABI 全打会让包从 70MB 涨到 117MB。

        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }

    buildTypes {
        debug {
            // 模拟器是 x86_64、备机是 arm64 ⇒ 调试包双 ABI 都留，方便随便装。
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // P0-2 步骤 1：**复用 debug 签名**（`~/.android/debug.keystore`）。
            // 只有签名不变才能对已装的 debug 包**原地覆盖安装**；另建 keystore 会导致装不上、
            // 必须先卸载 ⇒ prefs / Room 索引 / 回收站台账全丢。
            // 注意：release 变体至今没在真机跑过冒烟，**出货口径仍是 debug**（tools/lq_ship.py 未改）。
            signingConfig = signingConfigs.getByName("debug")
            // r907：出货包只服务真机（arm64）。砍掉 x86_64 省 23.77 MB —— 已核实没有 reflect()/JNI
            // 靠 ABI 选分支的代码，两套 .so 字节完全相同。模拟器请用 debug 变体。
            ndk { abiFilters += "arm64-v8a" }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // r907：**刻意不设 packaging.useLegacyPackaging**。
    // 设成 true 会让 .so 在 APK 里被压缩：APK 从 34 → 18 MB，但装完照样解压回 /data，
    // 占用的存储**一分没少**，只是把体积从"下载时"挪到"安装后"（还多付一次解压时间）。
    // 本项目的包只有自己装（不是分发），所以默认的 store 方式才是对的：
    // APK 大一点无所谓，装完不额外占空间、启动直接 mmap 不额外解压。
    // 如果将来要发版给别人，再考虑打开它。

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    // r532（审查基线）：存量 lint 问题（48 个 slack 规则族结构类：ViewModelInjection/
    // ParameterOrder/ContentEmitter 等）固化进 baseline——只拦新增 Error；存量逐条修
    // 属大签名重构，另有轮次处理。
    lint {
        baseline = file("lint-baseline.xml")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // r543：截图回归（Roborazzi）。
    // Robolectric 必须读合并后的 manifest，否则 createComposeRule 找不到 ComponentActivity
    // （ui-test-manifest 是 debugImplementation，靠 manifest 合并进 debug 变体）。
    // ⚠️ 因此 Robolectric 必须 ≥4.15：本工程 targetSdk=36，4.12.2 只认到 34，
    // 开了这个开关会让全量单测以 initializationError 集体变红（实测 27 条）。
    // NATIVE 图形只在截图测试类上用 @GraphicsMode(NATIVE)，不设全局属性。
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// r545：detekt 走 Gradle 任务（不再是手动 CLI），并挂上 Compose 专属规则集。
detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt.yml"))
    source.setFrom(files("src/main/java"))
    // r545：Compose 规则首跑 178 条（ModifierMissing 42 / ComposableParamOrder 41 /
    // ParameterNaming 24 / MutableStateAutoboxing 22 / LambdaParameterInRestartableEffect 18 …）。
    // 绝大多数是本项目有意为之（页面级 Composable 不传 modifier、VM 下传），
    // 所以和 lint 一样走 baseline：**冻结存量、只拦新增**。
    // 真正的技术债（Autoboxing / RestartableEffect / ContentSlotReused / MultipleEmitters）
    // 已记进 HANDOFF 待办，逐条另轮清。
    baseline = file("detekt-baseline.xml")
}

dependencies {
    // r518（审查工具轮）：Slack 官方 Compose 专属 lint 规则——Modifier 顺序/可组合命名/状态提升/M2 残留。
    // 只挂 lintChecks 不进 APK；报告走 :app:lintDebug，逐项修后按需收紧。
    lintChecks("com.slack.lint.compose:compose-lint-checks:1.4.2")
    // r431：移除 io.github.kyant0:backdrop:1.0.4（r427 引入的液态玻璃库 POC）。
    // 原因：其 layerBackdrop/drawBackdrop 在同一节点形成自引用循环，触发 RenderThread SIGSEGV，
    // 官方 FAQ 已列为 WRONG 用法；真机报「打开玻璃主题闪退」，r430 下架 POC 卡仅止血。
    // 回退到 r426 已真机验收的手写 Canvas 玻璃（LiquidGlass.kt / PhysicalLiquidGlass.kt）。
    // 以后若要重启库路线：先真机最小复现验证，再挂页面；见 docs/LIQUID-GLASS-UPSTREAM.md。

    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.exifinterface)

    // Compose
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.animation)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material.icons.extended)

    // Coil - High Performance Image Loading
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // r846（P1-03）：播放器从平台 VideoView 迁到 Media3 ExoPlayer。
    // 起因：VideoView 不支持 HDR 元数据 / 字幕 / 倍速 / 缓冲进度，且"右边留黑边"要靠手写 fitCover 补。
    // 用 PlayerView(useController=false) 当渲染面，控制栏仍自绘（r675/r759 的落点规则不依赖解码栈）。
    // 版本目录里 media3 1.5.1 早就有定义（原注释写着 for WebM），此前从未接进依赖。
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // Konfetti - Celebration Animation
    implementation(libs.konfetti.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    // r794：性能审计 §五 试点——不可变集合让 @Composable 的 List 参数可判 stable。
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.androidx.lifecycle.process)
    
    // Media Session (for Fluid Cloud)
    implementation(libs.androidx.media)

    // WebDAV transport (NAS mirror)
    implementation(libs.okhttp)

    // Room identity index
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // r544：截图文字搜索（中文 OCR）。bundled 模型 = 离线可用、不依赖 GMS，
    // 代价是 APK 变大（模型随包）。
    implementation(libs.mlkit.text.recognition.chinese)
    // r558：照片场景/物品识别（400+ 类，bundled 模型约 +5.7MB）
    implementation(libs.mlkit.image.labeling)

    // r200 ④ 后台周期扫描（只读 PROPFIND，绝不执行删除）
    implementation(libs.androidx.work.runtime.ktx)

    // Debug
    debugImplementation(libs.androidx.ui.tooling)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    // r543：JVM 截图回归（只进测试，不进 APK）
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    // r588：ComposablePreviewScanner——扫测试源集 @Preview 生成截图回归参数（只进测试）
    testImplementation(libs.composable.preview.scanner)
    testImplementation(libs.androidx.ui.test.junit4)
    // r543：ui-test-manifest 提供 ComponentActivity，供 createComposeRule 起宿主 Activity。
    // 必须挂 debugImplementation（合并进 debug 变体），Robolectric 单测与设备端 androidTest 共用这一份。
    debugImplementation(libs.androidx.ui.test.manifest)

    // task: androidtest —— 设备端（instrumentation）测试依赖。
    // 之前只有 testInstrumentationRunner 声明、没有 androidTest 源集与依赖 ⇒ 牌堆手势、删除端到端、
    // NAS 鉴权只能靠人眼验。compose ui-test 走同一个 Compose BOM，避免与 implementation 侧的
    // compose 版本错位（版本不一致会在运行时抛 NoSuchMethodError，编译期看不出来）。
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    // r545：Compose 专属 detekt 规则（Modifier/ContentEmitter/UnstableCollections 等）。
    // 只进静态检查，不进 APK。
    detektPlugins("io.nlopez.compose.rules:detekt:0.4.28")
}
