package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile

/**
 * r556：全库搜索的结果排序与分组（纯函数，带单测）。
 *
 * 两条规矩，用户拍板：
 * 1. **照片文字命中排在文件名命中前面** —— 相机照片文件名几乎全是 `IMG_` 开头，搜「IMG」
 *    时一万多张文件名命中会把真正的文字命中淹掉；这个功能卖的是「照片上的字」，
 *    文字命中天然更该靠前。
 * 2. 同档内按拍摄时间倒序（读不到拍摄时间退回修改时间），组序也跟着文字命中走 ——
 *    组内首位是文字命中的组排前面，否则 Camera 那种「张数多、时间新」的组永远占第一屏。
 *
 * 视频一律不参与：索引不认视频，文件名命中的视频塞进来会让人以为「搜到了视频里的字」。
 */
object PhotoSearchRanking {

    /**
     * 过滤 + 排序。
     *
     * @param hitKeys OCR 索引命中的 `ImageFile.key` 集合（SQL LIKE 查出来的那一批）。
     */
    fun rank(
        images: List<ImageFile>,
        query: String,
        hitKeys: Set<String>
    ): List<ImageFile> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return images.asSequence()
            .filter { !it.isVideo && (it.key in hitKeys || it.displayName.contains(q, ignoreCase = true)) }
            .sortedWith(
                compareByDescending<ImageFile> { it.key in hitKeys }
                    .thenByDescending { it.timeForSort() }
            )
            .toList()
    }

    /** 按来源相册分组，组序：组内首位是文字命中 → 组内最新时间。 */
    fun groupByAlbum(
        results: List<ImageFile>,
        hitKeys: Set<String>
    ): List<Pair<String, List<ImageFile>>> =
        results
            .groupBy { image -> image.bucketDisplayName?.takeIf { it.isNotBlank() } ?: "其他" }
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, List<ImageFile>>> { (_, list) ->
                    list.firstOrNull()?.key in hitKeys
                }.thenByDescending { (_, list) ->
                    list.maxOfOrNull { it.timeForSort() } ?: 0L
                }
            )

    private fun ImageFile.timeForSort(): Long = dateTaken ?: dateModified
}
