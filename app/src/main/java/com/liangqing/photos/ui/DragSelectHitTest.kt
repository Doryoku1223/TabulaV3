package com.liangqing.photos.ui

/**
 * 拖选的命中计算：把网格里的手指坐标换算成"第几项"。
 *
 * 做成纯函数是因为这是拖选唯一会错的地方 —— 算错一个格子，就会勾上不该动的照片，
 * 而这一步之后是"移入回收站/隔离区"。所以它必须能在没有 Compose 的单测里逐项钉住。
 *
 * 前提（与 `MediaBrowser` 的网格一致）：`GridCells.Fixed(columns)`、每格正方形、
 * 格子间距与内边距固定。列表模式不用这个，它靠行高均匀同样成立，但调用方传 columns = 1。
 */
object DragSelectHitTest {

    /**
     * @param x/y 手指在网格视口内的坐标（像素）
     * @param viewportWidth 网格视口宽度（像素）
     * @param firstVisibleIndex 当前第一个可见项的索引（LazyGridState）
     * @param firstVisibleOffset 第一个可见项被滚出的像素（LazyGridState）
     * @return 命中的项索引；落在间距/内边距/越界时返回 null
     */
    fun indexAt(
        x: Float,
        y: Float,
        viewportWidth: Float,
        columns: Int,
        paddingPx: Float,
        spacingPx: Float,
        firstVisibleIndex: Int,
        firstVisibleOffset: Float,
        itemCount: Int,
        aspectRatio: Float = 1f
    ): Int? {
        if (columns <= 0 || itemCount <= 0 || viewportWidth <= 0f) return null

        val usable = viewportWidth - 2 * paddingPx - (columns - 1) * spacingPx
        if (usable <= 0f) return null
        val cell = usable / columns
        val cellHeight = cell / aspectRatio

        val gridTop = paddingPx - firstVisibleOffset
        val rowFloat = (y - gridTop + spacingPx / 2f) / (cellHeight + spacingPx)
        val row = kotlin.math.floor(rowFloat).toInt()
        val colFloat = (x - paddingPx + spacingPx / 2f) / (cell + spacingPx)
        val col = kotlin.math.floor(colFloat).toInt()
        if (row < 0 || col < 0 || col >= columns) return null

        // 落在格子之间的缝里也算命中最近的格子：拖选时手指不会精确落在中心，
        // 缝隙里"没反应"的体感比多勾一格更糟（多勾可以再点一下取消）。
        val index = firstVisibleIndex + row * columns + col
        return if (index in 0 until itemCount) index else null
    }
}
