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
 * **r379（2026-11-11，用户三拍板）**：口径推广到**图库页 + 卡片页**——两页顶栏可见墨迹也做成
 * 20/20（[TOP_BAR_END_ACTION] / [GALLERY_TITLE_OFFSET] / [DECK_DATE_OFFSET] / [DECK_INDEX_OFFSET]），
 * 图库**选择模式**一并归一（[TOP_BAR_END_SELECTION] + [CLOSE_OFFSET]），
 * NAS 段头刷新钮与副标题右缘同线（[NAS_REFRESH_OFFSET]，③C1）。
 * ⚠️ 与 r307 那批不同：r379 里有几个常量的内缩来自**文字字形 bearing**，
 * 换字体（真机 MiSans）或换字号会变，属**带已知残差的近似**，各项残差写在各自 KDoc 里。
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

    // ---- r379（用户 2026-11-11 三拍板）：图库页 + 卡片页顶栏归一到 20/20；
    //      图库选择模式也归一；NAS 段头刷新钮与副标题右缘同线（③C1）。
    //      下面带「实测」的 dp 值都是 emulator-5554（1080×2400 / density 420 / 2.625px per dp）
    //      浅色下 `screencap` 逐像素量出来的，不是算出来的。换字体/换字号必须重量。

    /**
     * 实测：Material `Outlined.Settings` 齿轮 path 在 24dp viewport 里的右侧内缩 **2.38dp**。
     * 与 [ARROW_BACK_GLYPH_INSET] 同性质——图标事实，不是拍板值。
     */
    val SETTINGS_GLYPH_INSET = 2.38.dp

    /**
     * 图库页 / 卡片页**正常模式**顶栏右端内边距：`20 − (44−24)/2 − 2.38 = 7.62dp`。
     * 44dp 是 `ActionIconButton` 的 chip、24dp 是里面的图标盒。
     * 改前 end=20dp 时齿轮墨迹距右 32.38dp，比左侧「图库」的 22.10dp 深 10.28dp。
     *
     * ⚠️ 只给正常模式用。选择模式末尾是 TextButton 不是 chip，走 [TOP_BAR_END_SELECTION]。
     */
    val TOP_BAR_END_ACTION = 7.62.dp

    /** 实测：「图库」`LqFont.Display` Bold 首字左侧 bearing **2.10dp**（墨迹左 22.10dp）。 */
    val GALLERY_TITLE_GLYPH_INSET = 2.1.dp

    /** 抵消 [GALLERY_TITLE_GLYPH_INSET]，让「图库」可见墨迹左缘落在 20dp。 */
    val GALLERY_TITLE_OFFSET = (-2.1).dp

    /**
     * 实测：卡片页日期模式文案恒为 `yyyy MMM`（"2026 Nov"），首位永远是「2」，
     * `LqFont.Display` Bold 下 bearing **1.33dp** ⇒ 定值，可精确抵消。
     */
    val DECK_DATE_GLYPH_INSET = 1.33.dp

    /** 抵消 [DECK_DATE_GLYPH_INSET]。日期模式可见墨迹左缘正好 20dp。 */
    val DECK_DATE_OFFSET = (-1.33).dp

    /**
     * 卡片页索引模式（"1/15"，`LqFont.Hero` Bold）首位数字 bearing **随数字变**：
     * `3/4/7` = 1.333dp（墨迹左 56px）、`2/9` = 1.714dp、`5/6/8` = 2.095dp、`1` = 3.619dp（62px）。
     * 根因是等宽数字（tabular figures）把窄字形「1」居中，左留白最大。
     *
     * 取中值 `(56+62)/2 − 52.5 = 6.5px = 2.476dp` 使最大误差最小 ⇒ 墨迹左缘 **18.86…21.14dp**。
     * **这是已知残差，不是没量准**：单个固定 offset 做不到每个索引都正好 20dp。
     * 这个 ±1.14dp 的左右微动在 r379 之前就存在（6px），只是基准线偏了 2.1dp。
     * 要彻底消除得运行时读字形 path（`TextLayoutResult.getPathForRange`），本轮有意不做。
     */
    val DECK_INDEX_OFFSET = (-2.476).dp

    /**
     * 实测：图库选择模式末尾「操作」`TextButton` 的横向内缩 **14dp**
     * = M3 `TextButtonContentPadding` 12dp + `minWidth 58dp` 居中补的 2dp。
     * ⚠️ 那 2dp 随文案宽度变（「全选」/「取消」都是两个汉字，宽度相同故稳定）。
     */
    val SELECTION_TEXT_BUTTON_INSET = 14.dp

    /** 实测：「操作」末字「作」`LqFont.Body` Medium 的右侧 bearing **1.05dp**。 */
    val SELECTION_TRAILING_GLYPH_INSET = 1.05.dp

    /**
     * 图库**选择模式**顶栏右端内边距：`20 − 14 − 1.05 = 4.95dp`。
     * 改前 end=20dp 时「操作」墨迹距右 35.05dp。左端同时回到 [TOP_BAR_HORIZONTAL] + [CLOSE_OFFSET]。
     */
    val TOP_BAR_END_SELECTION = 4.95.dp

    /** 实测：`Outlined.Refresh` path 在 18dp 图标盒里的右侧内缩 **2.90dp**。 */
    val NAS_REFRESH_GLYPH_INSET = 2.9.dp

    /** 实测：段头副标题「N 个图集」末字「集」右侧 bearing **1.14dp**（16dp padding ⇒ 距右 17.14dp）。 */
    val SECTION_SUBTITLE_GLYPH_INSET = 1.14.dp

    /**
     * ③C1：NAS 段头刷新钮右移量 `(32−18)/2 + 2.90 − 1.14 = 8.76dp`，
     * 让刷新笔画右缘与「N 个图集」右缘同落在距右 17.14dp。
     * 代价：32dp 点击盒右缘离屏缘只剩 `16 − 8.76 = 7.24dp`（仍在屏内）。
     */
    val NAS_REFRESH_OFFSET = 8.76.dp
}
