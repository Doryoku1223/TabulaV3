package com.liangqing.photos.deck

/**
 * r880：「牌堆还剩几张」的**唯一算法**。
 *
 * ## 为什么要有这个文件（真机实测出来的口径 bug）
 * 同屏上曾并存两种算法：
 * - 卡片角标「第 1 张，共 15 张」→ `items.size`
 * - 底部「14 张待整理」→ `items.size - currentIndex - 1`（**不含手里这张**）
 *
 * 于是首张永远差 1（15 vs 14），用户看到的就是「首页说 14、进去却是 15 张」。
 * 看起来像两份数据不同源，其实是同一份数据算了两遍、减的地方不一样。
 *
 * 定口径：**「还剩 N 张」= 包含当前这张**（它就是「还要处理几张」的自然读法）。
 * - 首张：total 张（与卡片角标一致）；
 * - 末张：1 张；
 * - 走完：0。
 *
 * 谁要"不含当前张"的语义，请显式减 1 并写清理由 —— 不要在这里分叉出第二个函数。
 */
object DeckProgress {

    /**
     * @param total 本批总数
     * @param index 当前索引（可能越界：完成页/空批时调用方会传越界值）
     */
    fun remaining(total: Int, index: Int): Int {
        if (total <= 0) return 0
        return (total - index).coerceIn(0, total)
    }

    /** 「第 N 张」的 1 基序号（越界时钳到合法区间，卡片角标不会出现「第 0 张」或「第 16 张」）。 */
    fun position(total: Int, index: Int): Int {
        if (total <= 0) return 0
        return (index + 1).coerceIn(1, total)
    }
}
