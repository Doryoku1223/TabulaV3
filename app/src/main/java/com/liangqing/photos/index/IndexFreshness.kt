package com.liangqing.photos.index

/**
 * 索引新鲜度判定（r850 / P1-05）：文字索引（OCR）与场景标签索引**共用这一条规则**。
 *
 * 为什么要有这个文件：两套索引此前各写一份一模一样的判断
 * （`images.count { !it.isVideo && indexedSizes[it.key] != it.size }`，见
 * `OcrIndexer.pendingCount` / `VisionIndexer.pendingCount`），改规则得记得改两处 ——
 * 这正是 P1-05 说的"两处各写一套要不要重算的判断"。
 *
 * **为什么仍是 size 单键、没上 `uri + mtime + size` 三元组**（审计原建议）：
 * 两张表（`ocr_index.db` / `vision_index.db`）目前只存了大小，要加 mtime 得改表结构 + 写迁移；
 * 而收益只覆盖"同一路径被等大小内容覆盖"这种极窄情况（编辑/替换照片几乎必然改变 size）。
 * 收掉重复、把规则留在一处可改，是这一步的真实收益；三元组等有实际误判案例再上。
 *
 * @param cachedSize 索引库里记录的大小；`null` = 这张从没索引过。
 */
internal object IndexFreshness {

    /**
     * 是否**需要**（重新）索引。
     *
     * - 没索引过（null）⇒ true
     * - 大小变了 ⇒ true（照片被编辑/替换，旧索引里的内容已经不属于这张图）
     * - 大小没变 ⇒ false（视频由调用方先用 `!it.isVideo` 排除，不在这里判）
     */
    fun needsIndex(cachedSize: Long?, currentSize: Long): Boolean = cachedSize != currentSize
}
