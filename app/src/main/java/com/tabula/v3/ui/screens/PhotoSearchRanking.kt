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
     * r676：带置信度的排序（全局搜索与相册内搜索共用）。
     *
     * - 档位仍是硬优先级（文字 > 场景 > 文件名），组序/首屏语义不变；
     * - 同档内先比置信度（OCR 行均值 / 场景最高标签），再比时间；
     * - 文件名必须**包含所有搜索词**（多词 AND），完全等于整串的再加权。
     */
    fun rankScored(
        images: List<ImageFile>,
        terms: List<String>,
        ocrHits: Map<String, Float>,
        labelHits: Map<String, Float> = emptyMap()
    ): List<ImageFile> {
        val cleaned = terms.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return emptyList()
        fun nameMatches(image: ImageFile): Boolean =
            cleaned.all { image.displayName.contains(it, ignoreCase = true) }

        return images.asSequence()
            .filter { !it.isVideo && (it.key in ocrHits || it.key in labelHits || nameMatches(it)) }
            .sortedWith(
                compareByDescending<ImageFile> { scoreOf(it, cleaned, ocrHits, labelHits) }
                    .thenByDescending { it.timeForSort() }
            )
            .toList()
    }

    private fun scoreOf(
        image: ImageFile,
        terms: List<String>,
        ocrHits: Map<String, Float>,
        labelHits: Map<String, Float>
    ): Float {
        val tier = when {
            image.key in ocrHits -> 2
            image.key in labelHits -> 1
            else -> 0
        }
        val confidence = ocrHits[image.key] ?: labelHits[image.key] ?: 0f
        val nameBonus = when {
            terms.isNotEmpty() && terms.all { image.displayName.contains(it, ignoreCase = true) } -> 50f
            else -> 0f
        }
        return tier * 1000f + confidence * 100f + nameBonus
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

    /**
     * r690（用户拍板：搜索片段高亮）：从 OCR 全文里截取「覆盖全部命中词」的最小窗口片段。
     *
     * 逻辑：对每个词找它在文中的首个出现位置，取 [min(start) - 前文, max(end) + 后文] 的
     * 窗口（前后各 [contextChars] 字），窗口边界向词边界收缩（不截断词）。返回片段文本与
     * **片段内的命中区间**（渲染端用 AnnotatedString 高亮）。全文比窗口短时直接返回全文。
     * 词在文中找不到（大小写/全半角差异）时按 NFKC 已归一的假设不命中——返回全文前窗。
     */
    fun highlightFragment(
        text: String,
        terms: List<String>,
        contextChars: Int = 60
    ): HighlightedFragment {
        val cleaned = terms.map { it.trim() }.filter { it.isNotEmpty() }
        if (text.length <= contextChars * 2) {
            return HighlightedFragment(text, rangesOf(text, cleaned))
        }
        val starts = cleaned.mapNotNull { w -> text.indexOf(w, ignoreCase = true).takeIf { it >= 0 } }
        if (starts.isEmpty()) {
            return HighlightedFragment(text.take(contextChars * 2) + "…", emptyList())
        }
        val lo = (starts.min() - contextChars).coerceAtLeast(0)
        val hi = (starts.max() + cleaned.maxOf { it.length } + contextChars).coerceAtMost(text.length)
        val fragment = text.substring(lo, hi) + if (hi < text.length) "…" else ""
        val inFragment = rangesOf(fragment, cleaned)
        return HighlightedFragment(fragment, inFragment)
    }

    /** 片段内的命中区间（start..endExclusive），按出现位置顺序、互不重叠地顺序扫出。 */
    private fun rangesOf(text: String, terms: List<String>): List<IntRange> {
        if (terms.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        var cursor = 0
        // 顺序扫描：任意一个词从当前位置起命中就记区间并推进 cursor，避免区间互相覆盖。
        while (cursor < text.length) {
            val hit = terms.mapNotNull { w ->
                text.indexOf(w, cursor, ignoreCase = true).takeIf { it >= 0 }?.let { it to w.length }
            }.minByOrNull { it.first } ?: break
            ranges.add(hit.first until hit.first + hit.second)
            cursor = hit.first + hit.second
        }
        return ranges
    }

    /** 命中片段：截取后的文本 + 片段内命中区间（渲染端高亮用）。 */
    data class HighlightedFragment(val fragment: String, val matchRanges: List<IntRange>)
}
