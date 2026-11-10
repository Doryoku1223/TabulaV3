package com.tabula.v3.ui.components

import androidx.compose.ui.unit.dp

/**
 * 页面级横向几何的唯一来源。
 *
 * **r306（2026-11-09）**：用户报障「NAS 清单顶部小字左右边距不统一、和其它组件也不统一」，
 * 拍板顶栏下方内容统一 [CONTENT_HORIZONTAL] = 20dp、顶栏自身 [TOP_BAR_HORIZONTAL] = 8dp。
 *
 * **r307（同日，用户改口 + 追加）**：撤回「左右都 20dp 图省事」的取法，改选「精确贴图标」，
 * 并要求「顶部图标左右两边边距一致、下面小字也一致」，进一步拍板**连可见笔画也要严丝合缝**。
 * 于是口径从「对齐图标盒」升级为「对齐**真正看得见的笔画**」：
 *
 * - 左：`IconButton 48dp` 里 24dp 箭头，Material `ArrowBack` 的 path 在 24dp viewport 里
 *   从 x=4 画到 x=20 ⇒ 笔画内缩 [ARROW_BACK_GLYPH_INSET] = 4dp。
 *   加 [ARROW_BACK_OFFSET] = −4dp **正好抵消**，可见笔画左缘 = `8 + (48−24)/2 + 4 − 4 = 20dp`。
 *   箭头形状、大小、48dp 点击区**一概不变**，只是整枚图标在按钮里左移 4dp。
 * - 右：`ViewModeToggle 34dp` 点击盒里 20dp 图标盒，`ModeIcon` 只画 83% 内盒
 *   （`20 × 0.83 = 16.6dp`）⇒ 可见笔画距 34dp 盒边缘 `(34 − 16.6)/2 = 8.7dp`。
 *   取 [TOP_BAR_END_TOGGLE] = `20 − 8.7 = 11.3dp`，可见笔画右缘正好落在 20dp。
 *
 * ⇒ 可见笔画 **20 / 20**、说明小字 **20 / 20**，四条基准线全部重合。
 *
 * ⚠️ **两端 padding 数值不同（start 8 / end 11.3）是刻意的「光学补偿」**：
 * 左右按钮盒尺寸不同（48dp vs 34dp）、图标盒内缩不同（24dp Material path 内缩 4dp vs
 * 自绘 83% 内盒），只要两端 padding 相同，左右就永远差 5dp（图标盒）或 7.3dp（可见笔画）。
 * **别把 11.3 改回 8「为了对称」**——数值不对称，视觉才对称。
 *
 * ⚠️ **范围（用户拍板）**：[TOP_BAR_END_TOGGLE] 与 [ARROW_BACK_OFFSET]
 * **只用于 NAS 四清单 + 隔离区这 5 页**（共用 `CollectionScreen` 顶栏）。
 * 手机图集页 / 回收站页顶栏最右是 48dp `IconButton`，且各 Material 图标 path 内缩互不相同
 * （"⋯" 约 10dp、定时器约 2dp），**没有跨图标的统一笔画数值**，故维持两端 8dp 不动。
 * 这些页在**图标盒**层面早已是 20/20，属已统一。
 *
 * ⚠️ 若以后改了 `ViewModeToggle` 的 34dp 点击盒 / 20dp 图标盒 / `ModeIcon` 的 0.83 比例，
 * 或换了返回箭头图标，**必须同步重算这里**：[PageInsetsTest] 的两条几何自洽断言会立刻变红。
 * 19/21dp 都不算「差不多」，取值被测试钉死。
 */
object PageInsets {

    /** 顶栏自身的横向内边距（通用页，两端相同）。8dp 让 48dp 按钮里的 24dp 图标盒落在 20dp。 */
    val TOP_BAR_HORIZONTAL = 8.dp

    /** 顶栏下方内容的横向内边距。四清单 / 隔离区的 subtitle 与 notice 一律用它。 */
    val CONTENT_HORIZONTAL = 20.dp

    /**
     * r307：NAS 清单页顶栏**右端**内边距，专用于右侧以 34dp `ViewModeToggle` 收尾的顶栏。
     * `20 − (34 − 20×0.83)/2 = 11.3dp`，让切换图标的**可见笔画**右缘落在 20dp。
     */
    val TOP_BAR_END_TOGGLE = 11.3.dp

    /** Material `ArrowBack` path 在 24dp viewport 中的左侧内缩（x=4..20）。属图标事实，不是拍板值。 */
    val ARROW_BACK_GLYPH_INSET = 4.dp

    /** r307 路线 A：抵消 [ARROW_BACK_GLYPH_INSET]，让可见笔画而非图标盒落在 20dp。 */
    val ARROW_BACK_OFFSET = (-4).dp

    /**
     * r374：Material `Rounded.Close` path 在 24dp viewport 中的两侧内缩（x=5..19）⇒ **5dp**，
     * 比 [ARROW_BACK_GLYPH_INSET] 深 1dp（B9，用户拍板抵消）。
     */
    val CLOSE_GLYPH_INSET = 5.dp

    /** r374（B9）：抵消 [CLOSE_GLYPH_INSET]，让选择模式 Close 的可见笔画与下方小字 20dp 对齐。 */
    val CLOSE_OFFSET = (-5).dp
}
