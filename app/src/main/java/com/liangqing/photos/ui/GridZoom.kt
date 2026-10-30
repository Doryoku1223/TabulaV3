package com.liangqing.photos.ui

/**
 * 双指捏合改宫格密度。
 *
 * 捏合放大 = 想看细节 = 列数变少、格子变大；捏合缩小 = 想扫得更快 = 列数变多。
 * 抽成纯函数是因为"捏了半天没反应"和"一下跳三档"都只能在这里修，也没法靠肉眼反复验。
 */
object GridZoom {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS = 6

    /** 累计捏到多少倍跨一档。太小会抖，太大会觉得没反应。 */
    const val STEP = 1.35f

    /**
     * @param accumulatedZoom 本次缩放开始以来累计的缩放倍数（>1 = 放大）
     * @return 应当显示的列数；没跨档时就是 [current]
     */
    fun columnsAfter(current: Int, accumulatedZoom: Float): Int {
        val next = when {
            accumulatedZoom >= STEP -> current - 1
            accumulatedZoom <= 1f / STEP -> current + 1
            else -> current
        }
        return next.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    /** 累计缩放是否已经跨过一档（到档位边界也要重置，否则反向捏要先把多出来的量捏回去）。 */
    fun crossedStep(accumulatedZoom: Float): Boolean =
        accumulatedZoom >= STEP || accumulatedZoom <= 1f / STEP
}
