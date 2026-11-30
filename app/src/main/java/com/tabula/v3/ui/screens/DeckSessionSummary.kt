package com.tabula.v3.ui.screens

/**
 * r943：回收站「还原」之后，「本次整理」小结（完成页的「N 张删除 / 已移入回收站 XX」）怎么改。
 *
 * ## 为什么还原要减
 * r844 拍过口径：「还原 = 回到还没整理过的状态」—— 连「已看过」标记都要清掉，
 * 否则用户在牌堆里再也看不到它。既然回到未整理状态，它就不该出现在**本次**整理的账上：
 * 唯一的删除证据是「在回收站里」，而它已经被捞出来了。
 * 牌堆内的「撤销」也是同一口径（`DeckScreen` 的 `markedCount - 1`），
 * 差别只是那条路径在同一屏内，跨屏的「回收站还原」原来没人记账。
 *
 * ## 为什么必须按「本会话删过的 key」求交集
 * `markedCount` / `markedBytes` 是**本次会话本批次**的累计。还原的那张可能是
 * **上一次会话**删的（那时 `markedCount` 根本没加过它），此时再减一次就成了假账 ——
 * 减掉的数字对不上任何一次加。所以只减 `deletedKeys`（本会话确实删过、且还没被减过）里有的那些。
 *
 * 纯函数，不碰 Compose / Android：单测直接跑（见 `DeckSessionSummaryTest`）。
 */
object DeckSessionSummary {

    /** 减完之后的三个值：直接回写给 `DeckLocalState` 的 `markedCount` / `markedBytes` / `recycledKeys`。 */
    data class Summary(val count: Int, val bytes: Long, val deletedKeys: Set<String>)

    /**
     * 减掉「本会话删过、又被还原」的那几张。取交集后从 [Summary.deletedKeys] 里移除，
     * 保证同一次还原的事件重放（`seq` 递增、内容相同）不会减第二次。
     *
     * 夹 ≥0：字节与小计理论上不会过头（每加一次才可能减一次），但状态是跨屏共享的，
     * 宁可显示 0 也不能显示负数。
     *
     * @param count 当前 `markedCount`
     * @param bytes 当前 `markedBytes`
     * @param deletedKeys 本会话确实删过、且仍算在小结里的照片 key
     * @param restored 本次被还原的照片（key → 字节数），来自 `DeckRestorePush.images`
     */
    fun afterRestore(
        count: Int,
        bytes: Long,
        deletedKeys: Set<String>,
        restored: Map<String, Long>
    ): Summary {
        val hit = deletedKeys.intersect(restored.keys)
        if (hit.isEmpty()) return Summary(count, bytes, deletedKeys)
        return Summary(
            count = (count - hit.size).coerceAtLeast(0),
            bytes = (bytes - hit.sumOf { restored.getValue(it) }).coerceAtLeast(0L),
            deletedKeys = deletedKeys - hit
        )
    }
}
