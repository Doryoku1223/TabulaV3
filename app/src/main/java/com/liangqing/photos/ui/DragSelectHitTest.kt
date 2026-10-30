package com.liangqing.photos.ui

/**
 * 拖选的命中计算：把手指坐标换算成"第几项"。
 *
 * 做成纯函数是因为这是拖选唯一会错的地方 —— 算错一个格子，就会勾上不该动的照片，
 * 而这一步之后是"移入回收站/隔离区"。所以它必须能在没有 Compose 的单测里逐项钉住。
 *
 * 输入不再是"内边距 + 间距 + 列数"再反推：格子尺寸由内容缩放决定，反推迟早差半格。
 * 调用方直接把 LazyGrid 自己算好的可见项矩形（`visibleItemsInfo` 的 offset/size）传进来。
 */
data class CellBounds(
    val index: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

object DragSelectHitTest {

    /**
     * @param cells 当前可见项的矩形，坐标与手指同属网格视口
     * @param slackPx 缝隙容差。格子之间有空隙，手指落在缝里"没反应"的体感比多勾一格更糟
     *   （多勾可以再点一下取消）；但超出一个间距就算真的滑出网格了，不能瞎勾最边上那格。
     * @return 命中的项索引；落在容差之外时返回 null
     */
    fun indexAt(x: Float, y: Float, cells: List<CellBounds>, slackPx: Float = 0f): Int? {
        var best: CellBounds? = null
        var bestDistance = Float.MAX_VALUE
        for (cell in cells) {
            val dx = maxOf(0f, maxOf(cell.left - x, x - cell.right))
            val dy = maxOf(0f, maxOf(cell.top - y, y - cell.bottom))
            if (dx == 0f && dy == 0f) return cell.index
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = cell
            }
        }
        return best?.takeIf { bestDistance <= slackPx * slackPx }?.index
    }
}
