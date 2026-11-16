pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // r558：加一条国内镜像放在 google() 前面。起因：新增 ML Kit 图像标签依赖时
        // dl.google.com 连续三次 Read timed out（20 分钟没下下来），阿里云镜像命中同一批
        // artifact。google() 保留在后面兜底，阿里云没有的仍回源官方仓库。
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        google()
        mavenCentral()
        // JitPack for AndroidLiquidGlassView
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "TabulaV3"
include(":app")
