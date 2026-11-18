package com.tabula.v3.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tabula.v3.data.repository.CleanupStatsStore
import com.tabula.v3.data.repository.DuplicateHandledStore
import com.tabula.v3.data.repository.SimilarGroup

/**
 * r615：[DuplicateListScreen] 的本地状态容器。
 *
 * `var x by remember { mutableStateOf(...) }` 每个都占一个寄存器（状态对象本身），
 * 本页面原来有 14 个，加 5 参数与 390 行函数体把方法顶到 179（dex 红线 255，作业单首选）。
 * 收进一个 @Stable 对象后，函数作用域里只剩 `local` 一个引用。
 *
 * 口径同 r610 的 CollectionLocalState：字段一律 `by mutableStateOf`，
 * 三个初值（累计战果 / 已处理记录 / 通知权限）要读持久层，由调用方在 `remember { }` 里传入。
 */
@Stable
internal class DuplicateListLocalState(
    initialCumStats: CleanupStatsStore.Stats,
    initialHandledRecords: List<DuplicateHandledStore.Entry>,
    initialNotifyGranted: Boolean,
) {
    /** r249：清理战果累计（全 App 软删链路尾端累加，持久化）。 */
    var cumStats by mutableStateOf(initialCumStats)

    /** 检测结果：null = 检测中。 */
    var groups by mutableStateOf<List<SimilarGroup>?>(null)
    var removedKeys by mutableStateOf(setOf<String>())
    var handledKeys by mutableStateOf(setOf<String>())
    var scanTick by mutableIntStateOf(0)
    var feedback by mutableStateOf("")

    /** r245：本轮累计删了几张。用户反馈「删多张都是 1」，所以反馈里写累计数。 */
    var deletedThisSession by mutableIntStateOf(0)
    var zoom by mutableStateOf(ZoomViewState())
    var hintName by mutableStateOf<String?>(null)
    var fullOpen by mutableStateOf(false)
    var fullStartIndex by mutableIntStateOf(0)

    /** r247：翻看游标——1× 水平滑切上/下一组（不处理当前组）。 */
    var cursorIndex by mutableIntStateOf(0)

    /** r248：已处理记录（跳过/保留持久化）；反悔走已处理记录页。 */
    var handledRecords by mutableStateOf(initialHandledRecords)
    var showHandled by mutableStateOf(false)

    /** 通知权限现状（POST_NOTIFICATIONS 授权回执刷新）。 */
    var notifyGranted by mutableStateOf(initialNotifyGranted)
}
