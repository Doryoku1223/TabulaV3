package com.tabula.v3.ui.screens

import com.liangqing.photos.ui.CollectionEntry
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionFilters
import com.liangqing.photos.ui.CollectionSort
import com.liangqing.photos.ui.CollectionSorts
import com.liangqing.photos.ui.mimeFromName
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.MonthTimelinePolicy

// task: split-albumpipeline

/**
 * r347 / U2：相册内容的派生管线快照。
 *
 * 这条管线（建 key 索引 → 逐条造 CollectionEntry → 筛选 → 排序 → 分组 cells →
 * 月份索引）成本全是 O(图集张数)，原来整条在组合期主线程跑：2000 张的图集实测
 * 冻住一帧 **4950ms**（4 张的图集 105ms），用户看到的就是「点瓦片进浏览页卡住、
 * 图片越多越明显」。现在整体挪到 [Dispatchers.Default]，组合期只读结果。
 *
 * [source] 认的是输入列表身份：同一个图集换筛选/排序时保留上一版结果（不闪空），
 * 换了图集立即失效（绝不把上一个图集的 cells 闪出来）。
 */
internal data class AlbumPipelineCache(
    val source: List<ImageFile>? = null,
    val sortedImages: List<ImageFile> = emptyList(),
    val gridCells: List<GalleryCell> = emptyList(),
    val timelineMonths: List<Int> = emptyList(),
    val tileMonthsByIndex: List<Int?> = emptyList(),
    val monthIndexMap: Map<Int, Int> = emptyMap()
)

/** 纯计算、无状态：所有输入显式传参，跑在 IO/Default 线程上（r347）。 */
internal fun buildAlbumPipeline(
    images: List<ImageFile>,
    filter: CollectionFilter,
    sort: CollectionSort,
    needsFeatureLookup: Boolean,
    timelineMonth: java.time.YearMonth?,
    groupPeriod: GalleryGrouping.Period,
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup?,
    /** r525（⑨）：文件名模糊搜索词（UI 状态，调用方传）。 */
    searchQuery: String = "",
    /**
     * r544：**截图 OCR 命中的 key**（调用方先用 SQL LIKE 查好再传进来）。
     * 管线跑在 Default 线程、拿不到 Context，所以这里只接结果、不查库。
     */
    ocrHitKeys: Set<String> = emptySet(),
    /**
     * r558：场景/物品标签命中的 key（`VisionQueryMap` 展开成英文词后查到的那批）。
     * 与 [ocrHitKeys] 同一套用法：管线跑在 Default 线程，只接结果、不查库。
     */
    visionHitKeys: Set<String> = emptySet(),
    /**
     * r590：地点索引（image.key → 城市+区县）。PLACE 档的组标签来源；
     * 管线跑在 Default 线程、不读 EXIF，索引由调用方在 IO 线程建好传进来。
     */
    placeLabels: Map<String, String> = emptyMap()
): AlbumPipelineCache {
    val byKey = images.associateBy { it.key }
    val entries = images.map { img ->
        val feature = if (needsFeatureLookup) featureLookup?.lookup(img.uri.toString()) else null
        CollectionEntry(
            id = img.key,
            title = img.displayName,
            subtitle = "",
            isVideo = img.isVideo,
            sizeBytes = img.size,
            timeMillis = img.dateModified,
            relativePath = img.relativePath,
            mimeType = img.mimeType ?: mimeFromName(img.displayName),
            isLive = feature?.isLive,
            isScreenRecording = feature?.isScreenRecording,
            durationMillis = img.durationMillis,
            // r591：按分辨率排序的数据源。用 displayWidth/displayHeight（已按 EXIF 旋转换过宽高），
            // 竖拍 4000×3000 与横拍 3000×4000 是同一个像素量，不会因为拍摄方向被排到两端。
            pixelCount = if (img.hasDimensionInfo) {
                img.actualWidth.toLong() * img.actualHeight.toLong()
            } else {
                null
            }
        )
    }
    val searched = CollectionSorts.apply(
        CollectionFilters.apply(
            entries, filter.copy(month = timelineMonth), System.currentTimeMillis()
        ).filter {
            // r525（⑨）：搜索谓词在管线内叠加（管线跑在 Default 线程，searchQuery 由调用方传入）。
            // r544：文件名 + 照片 OCR 文字，任一命中即保留（截图文件名是 Screenshot_2026...，
            // 按名字搜「订单号」永远搜不到，这正是要补的那条路）。
            // r676：多词 AND（每个词都要命中文件名 / 原文 / 拼音 / 首字母 / 场景）。
            val terms = SearchQueryText.terms(searchQuery)
            terms.isEmpty() || terms.all { term ->
                it.title.contains(term, ignoreCase = true) ||
                    it.id in ocrHitKeys ||
                    it.id in visionHitKeys
            }
        },
        sort
    )
    // r558（用户拍板）：搜索时「照片文字命中」排在「文件名命中」前面 —— 与全库搜索
    // （PhotoSearchRanking）同一口径。`sortedByDescending` 是稳定排序，命中档内保持用户选的排序。
    val ordered = if (searchQuery.isBlank()) {
        searched
    } else {
        // 三档：2 照片文字 > 1 场景标签 > 0 只有文件名（与全库搜索 PhotoSearchRanking 同口径）。
        // 稳定排序 ⇒ 同档内保持用户选的排序。
        searched.sortedByDescending {
            when {
                it.id in ocrHitKeys -> 2
                it.id in visionHitKeys -> 1
                else -> 0
            }
        }
    }
    val sorted = ordered.mapNotNull { byKey[it.id] }

    // r558：搜索态强制平铺。文字命中优先后，同一个月的照片会被拆成「命中段 + 未命中段」，
    // 按月/年分组就会冒出两个一模一样的组头（真机上一眼就是 bug）。搜索时 Dock 里也不显示分组项。
    val effectiveGroup = if (searchQuery.isBlank()) groupPeriod else GalleryGrouping.Period.NONE
    val cells = GalleryGrouping.cells(sorted, effectiveGroup) {
        placeLabels[it.key] ?: GalleryGrouping.UNKNOWN_PLACE
    }
    val months = MonthTimelinePolicy.distinctMonthsDesc(images.map { it.dateModified })
    val tileMonths = cells.map { cell ->
        (cell as? GalleryCell.Tile)?.let { MonthTimelinePolicy.monthKey(it.image.dateModified) }
    }
    return AlbumPipelineCache(
        source = images,
        sortedImages = sorted,
        gridCells = cells,
        timelineMonths = months,
        tileMonthsByIndex = tileMonths,
        monthIndexMap = MonthTimelinePolicy.firstIndexByMonth(tileMonths)
    )
}
