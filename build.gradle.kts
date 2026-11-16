// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.roborazzi) apply false
    // r545：把 detekt 从「手动 CLI」变成 Gradle 任务，才能挂 compose-rules 插件
    // （CLI 模式下 compose-rules 0.4.28 用 Kotlin 2.2 编译，和 detekt CLI 内置的 1.9 打架）。
    id("io.gitlab.arturbosch.detekt") version "1.23.8" apply false
}
