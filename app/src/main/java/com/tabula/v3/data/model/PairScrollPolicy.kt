package com.tabula.v3.data.model

import kotlin.math.abs

/**
 * r242：重复清单「固定显示框 + 同步卷动」的纯几何与手势判定。
 *
 * 用户口径：显示框尺寸与位置永不动，框内两张照片连成一条、手指上下滑时同步卷动；
 * **同步卷动只服务竖版照片** —— 两张横图不滚。这不是特判方向，而是纯几何的自然结果：
 * 满宽高度 h = W / (w/h)，两张 4:3 横图约 1.5W 能装进一屏，两张 3:4 竖图约 2.67W 装不下。
 *
 * 手势冲突：用户要「上下滑对比」也要「上滑即删」。可卷动时必须滚到底、继续超滚且垂直主导
 * 才删；不可卷动（横图）时没有卷动抢手势，上滑直接就是删除。两种都每次只软删 1 张 + 撤销。
 *
 * 全部为纯函数，Composable 里不许再写这套算术。
 */
object PairScrollPolicy {

    /** 与图库查看器 r202 的处置阈值保持一致。 */
    const val DELETE_THRESHOLD_PX = 180f

    /** 极端长截图/全景不让某一张把整条内容撑到不可用。 */
    private const val MIN_ASPECT = 0.25f
    private const val MAX_ASPECT = 4f
    private const val VERTICAL_DOMINANCE = 1.2f

    /**
     * 照片在满宽 W 下按原始比例完整显示所需的高度（不裁切、不压缩）。
     * 宽高必须传「EXIF 修正后的显示宽高」（ImageFile.actualWidth / actualHeight），
     * 否则旋转 90° 的照片会被算反。
     */
    fun fullWidthHeight(widthPx: Float, displayWidth: Int, displayHeight: Int): Float {
        if (widthPx <= 0f || displayWidth <= 0 || displayHeight <= 0) return 0f
        val aspect = (displayWidth.toFloat() / displayHeight.toFloat())
            .coerceIn(MIN_ASPECT, MAX_ASPECT)
        return widthPx / aspect
    }

    /** 整条内容高度：图A + 信息A + 分隔 + 图B + 信息B。 */
    fun contentHeight(
        firstHeight: Float,
        secondHeight: Float,
        infoHeight: Float,
        divider: Float
    ): Float = firstHeight + infoHeight + divider + secondHeight + infoHeight

    fun maxScroll(contentHeight: Float, viewportHeight: Float): Float =
        (contentHeight - viewportHeight).coerceAtLeast(0f)

    /** 横图对：内容装得下 → 不卷动；竖图对：装不下 → 卷动。 */
    fun needsScroll(contentHeight: Float, viewportHeight: Float): Boolean =
        contentHeight > viewportHeight + 1f

    /** scrollY 用负值表示内容上移，范围 [-maxScroll, 0]。 */
    fun clampScroll(scrollY: Float, contentHeight: Float, viewportHeight: Float): Float =
        scrollY.coerceIn(-maxScroll(contentHeight, viewportHeight), 0f)

    /** 视野中心落在哪一段（0 = 第一张，1 = 第二张），决定上滑删除的目标与绿条文件名。 */
    fun focusIndex(scrollY: Float, firstBlockHeight: Float, viewportHeight: Float): Int {
        val center = -scrollY + viewportHeight / 2f
        return if (center < firstBlockHeight) 0 else 1
    }

    /**
     * 是否触发上滑删除。
     * @param scrollable 当前这对是否需要卷动（见 [needsScroll]）
     * @param atBottom   可卷动时是否已滚到底
     */
    fun shouldDelete(scrollable: Boolean, atBottom: Boolean, dragY: Float, dragX: Float): Boolean {
        val vertical = dragY < -DELETE_THRESHOLD_PX &&
            abs(dragY) > abs(dragX) * VERTICAL_DOMINANCE
        if (!vertical) return false
        return if (scrollable) atBottom else true
    }
}
