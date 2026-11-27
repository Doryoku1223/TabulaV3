package com.tabula.v3.ui.screens

import android.content.Context
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile

/**
 * 清空回收站确认弹窗里的「分相册明细」。
 *
 * 清空是不可逆操作的入口（其实是移入系统最近删除，30 天内可捞回，但用户在那里看不到分组），
 * 所以弹窗要在他按下之前说清楚**这堆东西都来自哪些相册**。只列前几组，
 * 剩下的折成一行，弹窗高度不会随相册数爆炸。
 *
 * 纯函数：分组顺序、折叠规则、计数守恒都值得单测（少算一项等于骗人）。
 */
object RecycleClearSummary {

    /** 弹窗里最多显示几行（含"另有 N 个相册"那一行）。 */
    const val MAX_LINES = 3

    data class AlbumCount(val album: String, val count: Int)

    data class Summary(
        val shown: List<AlbumCount>,
        /** 被折叠掉的相册数；0 表示全部列完了。 */
        val restAlbums: Int,
        val restCount: Int
    )

    /**
     * 按**项数降序**排版（同数量按相册名升序，保证每次打开顺序一致），
     * 超过 [maxLines] 时留一行放折叠信息，不丢计数。
     */
    fun summarize(images: List<ImageFile>, maxLines: Int = MAX_LINES): Summary {
        require(maxLines >= 1) { "maxLines 至少为 1" }
        if (images.isEmpty()) return Summary(emptyList(), 0, 0)

        val grouped = images
            .groupBy(RecycleGrouping::albumOf)
            .map { (album, items) -> AlbumCount(album, items.size) }
            .sortedWith(compareByDescending<AlbumCount> { it.count }.thenBy { it.album })

        if (grouped.size <= maxLines) return Summary(grouped, 0, 0)

        val shown = grouped.take(maxLines - 1)
        val rest = grouped.drop(maxLines - 1)
        return Summary(
            shown = shown,
            restAlbums = rest.size,
            restCount = rest.sumOf { it.count }
        )
    }

    /**
     * 弹窗正文里的若干行，例如 `["相机 · 3 项", "另有 2 个相册 · 5 项"]`。
     *
     * task: i18n-tail-3：行文案进资源；分组与折叠仍是纯逻辑（[summarize] 不碰 Context），
     * 只有拼字符串这一步需要 Context。相册名本身（含 [RecycleGrouping] 的「未分类」）是数据，不翻译。
     */
    fun lines(context: Context, images: List<ImageFile>, maxLines: Int = MAX_LINES): List<String> {
        val summary = summarize(images, maxLines)
        val lines = summary.shown.map { context.getString(R.string.rcs_line, it.album, it.count) }
        return if (summary.restAlbums > 0) {
            lines + context.getString(R.string.rcs_rest, summary.restAlbums, summary.restCount)
        } else {
            lines
        }
    }
}
