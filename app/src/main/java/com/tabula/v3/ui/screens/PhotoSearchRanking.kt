package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.ImageFile

/**
 * r556 建立、r558 加入场景标签：全库搜索的结果排序与分组（纯函数，带单测）。
 *
 * 三档优先级（用户拍板）：
 * 1. **照片文字命中**（OCR）—— 用户输入的就是照片上的字，最准；
 * 2. **场景/物品命中**（r558 图像标签，如「河流」→ river/water）；
 * 3. 文件名命中 —— 相机照片文件名几乎全是 `IMG_` 开头，搜「IMG」时一万多张文件名命中
 *    会把真正的命中淹掉，所以它永远排最后。
 *
 * 同档内按拍摄时间倒序（读不到拍摄时间退回修改时间）；组序也跟着档位走，
 * 否则 Camera 那种「张数多、时间新」的组永远占第一屏。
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
        hitKeys: Set<String>,
        /** r558：场景/物品标签命中的 key（VisionQueryMap 展开后的英文词查到的结果）。 */
        labelHitKeys: Set<String> = emptySet()
    ): List<ImageFile> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return images.asSequence()
            .filter {
                !it.isVideo && (
                    it.key in hitKeys ||
                        it.key in labelHitKeys ||
                        it.displayName.contains(q, ignoreCase = true)
                    )
            }
            .sortedWith(
                compareByDescending<ImageFile> { tierOf(it, hitKeys, labelHitKeys) }
                    .thenByDescending { it.timeForSort() }
            )
            .toList()
    }

    /**
     * 命中的档位：2 = 照片文字，1 = 场景标签，0 = 只有文件名。
     * 排序与分组都用它，别在两处各写一套高低判断。
     */
    private fun tierOf(
        image: ImageFile,
        hitKeys: Set<String>,
        labelHitKeys: Set<String>
    ): Int = when {
        image.key in hitKeys -> 2
        image.key in labelHitKeys -> 1
        else -> 0
    }

    /** 按来源相册分组，组序：组内首位的档位（文字 > 场景 > 文件名）→ 组内最新时间。 */
    fun groupByAlbum(
        results: List<ImageFile>,
        hitKeys: Set<String>,
        labelHitKeys: Set<String> = emptySet()
    ): List<Pair<String, List<ImageFile>>> =
        results
            .groupBy { image -> image.bucketDisplayName?.takeIf { it.isNotBlank() } ?: "其他" }
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, List<ImageFile>>> { (_, list) ->
                    list.firstOrNull()?.let { tierOf(it, hitKeys, labelHitKeys) } ?: 0
                }.thenByDescending { (_, list) ->
                    list.maxOfOrNull { it.timeForSort() } ?: 0L
                }
            )

    private fun ImageFile.timeForSort(): Long = dateTaken ?: dateModified
}
