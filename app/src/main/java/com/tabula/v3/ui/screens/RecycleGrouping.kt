package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile

/** 回收站网格里的一格：照片本身，或一个相册分组标题。 */
sealed interface RecycleCell {
    data class Tile(val image: ImageFile) : RecycleCell
    data class Header(val album: String, val count: Int) : RecycleCell
}

/**
 * 回收站列表的排布规则。**纯函数**，因为"分组后组的先后"和"哪些算同一组"是很容易想错的两件事：
 *
 * · 组的顺序跟着**组内最近一次删除**走，并跟随排序方向 —— 否则"最新在前"时
 *   刚删的东西会掉到一个按字母排在后面的组里，用户找不到。
 * · 拿不到相册名的归进 [UNGROUPED]，不猜、不丢弃 —— 丢了就是"照片在回收站里凭空消失"。
 */
object RecycleGrouping {

    const val UNGROUPED = "未分类"

    fun albumOf(image: ImageFile): String =
        image.bucketDisplayName?.takeIf { it.isNotBlank() } ?: UNGROUPED

    fun cells(
        images: List<ImageFile>,
        groupByAlbum: Boolean,
        sortDescending: Boolean
    ): List<RecycleCell> {
        val ordered = if (sortDescending) {
            images.sortedByDescending { it.deletedAt }
        } else {
            images.sortedBy { it.deletedAt }
        }
        if (!groupByAlbum) return ordered.map { RecycleCell.Tile(it) }

        return ordered.groupBy(::albumOf)
            .entries
            .sortedByDescending { entry ->
                val key = if (sortDescending) entry.value.maxOf { it.deletedAt } else entry.value.minOf { it.deletedAt }
                // 升序时取负：让"最早删的那组"排前面，与组内顺序同向。
                if (sortDescending) key else -key
            }
            .flatMap { entry ->
                listOf(RecycleCell.Header(entry.key, entry.value.size)) +
                    entry.value.map { RecycleCell.Tile(it) }
            }
    }
}
