package com.tabula.v3.ui.components

/**
 * r254：查看器画面框的边距规则 —— 两个查看器组件（`SwipeableViewerOverlay` 与牌堆的 `ViewerOverlay`）
 * 共用这一份，别再各写各的百分比（同一件事两处写会各自漂移，本项目栽过好几次）。
 *
 * 改前只有一条 `容器宽 × 95%`。实测后果：竖版 3:4 照片走"宽度受限"，
 * 1080px 宽的屏上画面框正好 1026px 宽 —— **左右各剩 27px（10dp）**，
 * 用户读作"查看器紧贴屏幕两边，和别处不统一"。真机模拟器实测画面框右缘 = 1026（uiautomator bounds）。
 *
 * 现在再叠一条"每侧至少 16dp"，两者取**更小的宽度**：
 * 手机上 27px → 42px；宽屏/平板上原来的 5% 上限本来就更宽，仍由比例那条说话，不会倒退。
 */
object ViewerFrame {

    const val WIDTH_FRACTION = 0.95f
    const val HEIGHT_FRACTION = 0.90f

    /** 每侧至少留出的 dp —— 与 App 里"页边距 16dp"这一档同一口径。 */
    const val MIN_EDGE_DP = 16f

    /** 画面框最大宽度（像素）。`density` 取 `LocalDensity.current.density`。 */
    fun maxWidthPx(containerWidthPx: Float, density: Float): Float {
        val byFraction = containerWidthPx * WIDTH_FRACTION
        val byInset = containerWidthPx - 2f * MIN_EDGE_DP * density
        return minOf(byFraction, byInset).coerceAtLeast(0f)
    }

    /** 画面框最大高度（像素）：沿用原来的 90% 上限（上下留给系统栏与底部胶囊行）。 */
    fun maxHeightPx(containerHeightPx: Float): Float = containerHeightPx * HEIGHT_FRACTION
}
