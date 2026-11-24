package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * r783（用户报障「备用机屏幕小，界面打挤，尤其牌堆顶部」+ 追加「其他页面也要做窄屏自适应，
 * 要适应多种屏幕比例和大小」）：**全 App 唯一的响应式尺寸来源**。
 *
 * 为什么要有这一个文件：之前所有尺寸都是写死的 dp，整套 UI 是按 iPhone 级宽度（390–430dp）调的。
 * 真机实测的备用机（S10e，系统把密度覆盖成 540dpi）逻辑宽度只有 **320dp** ——
 * 牌堆顶栏「日期 + 4 枚 44dp 图标 + 20dp 左边距」= 200 + 20 = 220dp 起步，
 * 日期只剩 ~100dp，于是贴着图标；确认框 `.width(320.dp)` 在 320dp 屏上等于**顶满整屏**。
 *
 * 三档（用户 2026-11-24 拍板）：
 * - `COMPACT`  < 400dp：320 / 360 / 375 / 393（小屏手机、iPhone 15 这一档）
 * - `REGULAR`  400–599dp：411 / 430（主流大屏手机）
 * - `EXPANDED` ≥ 600dp：平板、折叠展开、横屏、分屏
 *
 * 规矩（后续改 UI 请遵守）：
 * 1. **新代码不许再写死这些数字** —— 用这里的 token；确实只有这一处用的值才写死。
 * 2. `PageInsets` 那批「光学补偿」常量（11.3dp、−4dp 偏移）**不参与响应式** —— 它们说的是
 *    笔画位置，不是可用空间，随宽度变反而会错位。
 * 3. 宽屏一律用 [Modifier.lqContentWidth] 限宽居中，别让正文拉到 1200dp 宽（与
 *    `JustifiedNoteText` 的可读性口径一致）。
 */
enum class LqWidthClass { COMPACT, REGULAR, EXPANDED }

object LqResponsive {

    /** 窄屏上限（不含）。320/360/393 都落在这里。 */
    const val COMPACT_MAX_DP = 400

    /** 宽屏下限（含）。 */
    const val EXPANDED_MIN_DP = 600

    /** 宽屏正文最大宽度：再宽就不好读了。 */
    const val WIDE_CONTENT_MAX_DP = 640

    /** 纯函数，便于单测。 */
    fun of(widthDp: Int): LqWidthClass = when {
        widthDp < COMPACT_MAX_DP -> LqWidthClass.COMPACT
        widthDp >= EXPANDED_MIN_DP -> LqWidthClass.EXPANDED
        else -> LqWidthClass.REGULAR
    }

    @Composable
    fun widthClass(): LqWidthClass =
        of(LocalConfiguration.current.screenWidthDp)

    @Composable
    fun isCompact(): Boolean = widthClass() == LqWidthClass.COMPACT

    /** 页面横向内边距：窄屏 16（320dp 上 20dp 要吃掉 12.5% 宽），宽屏 24。 */
    @Composable
    fun contentHorizontal(): Dp = when (widthClass()) {
        LqWidthClass.COMPACT -> 16.dp
        LqWidthClass.REGULAR -> 20.dp
        LqWidthClass.EXPANDED -> 24.dp
    }

    /** 顶栏图标触摸块：窄屏 40（4 枚省 16dp），其余 44。 */
    @Composable
    fun actionSize(): Dp = if (isCompact()) 40.dp else 44.dp

    /** 顶栏图标间距：窄屏 6（3 个间距省 6dp），宽屏 10。 */
    @Composable
    fun actionGap(): Dp = when (widthClass()) {
        LqWidthClass.COMPACT -> 6.dp
        LqWidthClass.REGULAR -> 8.dp
        LqWidthClass.EXPANDED -> 10.dp
    }

    /** 居中标题两侧的安全边距（避开返回键与右侧动作）：窄屏 40，其余 52。 */
    @Composable
    fun topBarSideGutter(): Dp = if (isCompact()) 40.dp else 52.dp

    /**
     * 「图标 + 标题 + 右值」行里右值的最大宽。
     *
     * 窄屏必须一起收：原来写死 200dp，在 320dp 屏上「64dp 图标 + 200dp 右值」= 264dp，
     * 标题只剩 24dp —— 等于标题消失（护栏 `SettingsRowValueLayoutTest` 只管折行，管不到这个）。
     */
    @Composable
    fun rowValueMax(): Dp = when (widthClass()) {
        LqWidthClass.COMPACT -> 128.dp
        LqWidthClass.REGULAR -> 200.dp
        LqWidthClass.EXPANDED -> 240.dp
    }

    /** 确认框宽度：窄屏跟着屏宽走，320dp 屏上不再顶满整屏。 */
    @Composable
    fun dialogWidth(): Dp = when (widthClass()) {
        LqWidthClass.COMPACT -> 280.dp
        LqWidthClass.REGULAR -> 320.dp
        LqWidthClass.EXPANDED -> 360.dp
    }

    /**
     * **卡片式弹窗**（`Dialog(usePlatformDefaultWidth = false)` + 自己 `fillMaxWidth` 的那种）
     * 在宽屏下的最大宽度；窄屏/常规屏返回 [Dp.Infinity] = 不限（保持原有观感）。
     *
     * 为什么要单独一个令牌：`LqConfirmDialog` 有固定 `dialogWidth()`，但图集新建/重命名弹窗是
     * 自己写的 `fillMaxWidth()` + 24dp 外边距 —— 720dp 上卡片会被拉到 **672dp**，一个输入框
     * 横跨平板，正是用户说的「被拉满」。宽屏收到 360dp（与确认框同档），窄屏完全不动。
     */
    @Composable
    fun dialogCardMaxWidth(): Dp =
        if (widthClass() == LqWidthClass.EXPANDED) dialogWidth() else Dp.Infinity

    /**
     * 宽屏「对称补白」（r786）。返回 `(屏宽 − 内容上限) / 2`，宽屏才有值，其余为 0dp。
     *
     * 用法：把它**加到左右内边距上**（`start = base + wideSideGutter()`、`end = base + ...`），
     * 而不是给容器套一层限宽 Box —— 后者要改整棵布局结构（Row 里塞 Box 得重新缩进、容易碰坏），
     * 而加 padding 天然左右对称，也就是用户说的「牌堆顶部两边对齐」（日期与图标不再各贴一边）。
     */
    @Composable
    fun wideSideGutter(): Dp {
        val max = contentMaxWidth() ?: return 0.dp
        val width = LocalConfiguration.current.screenWidthDp.dp
        return ((width - max) / 2).coerceAtLeast(0.dp)
    }

    /**
     * 牌堆顶栏的宽屏补白（r786，用户拍板「对齐卡片」）。
     *
     * 牌堆这一页的主角是卡片（宽屏上限 520dp），顶栏若按正文的 640dp 补白，日期/图标会比
     * 卡片两端各外扩 40dp —— 720dp 上肉眼能看出"没对齐"。这里按卡片算，让**日期左缘、
     * 卡片左缘、底部胶囊**落在同一条竖线上；顺带把 4 枚图标往中间收，平板双手持握更好按。
     */
    @Composable
    fun deckSideGutter(): Dp {
        val cardMax = deckCardMaxWidth() ?: return 0.dp
        val width = LocalConfiguration.current.screenWidthDp.dp
        return ((width - cardMax) / 2).coerceAtLeast(0.dp)
    }

    /** 宽屏正文限宽；窄屏/常规屏返回 null = 不限。 */
    @Composable
    fun contentMaxWidth(): Dp? =
        if (widthClass() == LqWidthClass.EXPANDED) WIDE_CONTENT_MAX_DP.dp else null

    /**
     * 牌堆卡片最大宽（r784）。
     *
     * 720dp 上 `fillMaxSize` 会把一张竖图卡片拉到 720dp 宽 —— 真机看就是"一张巨大的图"，
     * 上下还留空。宽屏收到 520dp（≈ 一张 3:4 照片的舒适尺寸）并居中，与 `contentMaxWidth`
     * 分开，因为照片需要的宽度比正文小。
     */
    @Composable
    fun deckCardMaxWidth(): Dp? =
        if (widthClass() == LqWidthClass.EXPANDED) 520.dp else null

    /**
     * 图库首页（图集瓦片）列数（r784）。
     *
     * ⚠️ **r799 复查：这个令牌目前没有活的消费方。** 唯一的调用点在
     * `DraggableAlbumsGrid.kt`，而那份文件从 2026-11-06（r162 复盘）起就是**零引用死件**；
     * 真在渲染的是 `CategorizedAlbumsView.kt` 的 `DraggableAlbumsGridInternal`，
     * 列数是固定 3（`columnsPerRow = 3` + `GalleryTiles.COLUMNS = 3`），**窄屏宽屏都是 3 列**。
     * 也就是说 r784 当初「2 列 → 宽屏 3 列」在视觉上从未生效（720dp 上 3 列瓦片 226dp，r795 已目视合理）。
     * 要真改成响应式列数 = 改用户可见列数（窄屏会掉到 2 列），**必须先跟用户确认**。
     */
    @Composable
    fun albumGridColumns(): Int =
        if (widthClass() == LqWidthClass.EXPANDED) 3 else 2

    /**
     * 照片网格列数（r784）：尊重用户自己的列数偏好，宽屏**每档 +1 列**（上限 8）。
     * 只加不翻倍 —— 用户选 4 列是因为嫌瓦片大，宽屏直接翻到 8 列会打乱他的习惯。
     */
    @Composable
    fun photoGridColumns(userColumns: Int): Int =
        if (widthClass() == LqWidthClass.EXPANDED) (userColumns + 1).coerceAtMost(8) else userColumns
}

/**
 * 宽屏限宽（调用方负责居中，例如 `Column(horizontalAlignment = CenterHorizontally)`）。
 * 顺序要紧：先 `widthIn` 收最大约束，再 `fillMaxWidth` 填到这个上限。
 *
 * 写成**顶层**扩展而不是 object 内的成员扩展：成员扩展要 `with(LqResponsive) { ... }` 才能调，
 * 在每个页面里都套一层不值得（r783 编译报错踩到）。
 */
@Composable
fun Modifier.lqContentWidth(): Modifier {
    val max = LqResponsive.contentMaxWidth() ?: return this
    return this.widthIn(max = max).fillMaxWidth()
}
