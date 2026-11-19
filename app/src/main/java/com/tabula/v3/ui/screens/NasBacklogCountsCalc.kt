package com.tabula.v3.ui.screens

import com.liangqing.photos.deck.NasGalleryRow
import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.sync.BacklogReport
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.ui.components.NasBacklogCounts

/**
 * 图库「NAS 清单」四格的计数与封面计算，从 DeckScreen 主函数抽出（夜间主题 3，r135）。
 * 纯函数：输入 NAS ViewModel 的各个快照值，输出四格数据。
 *
 * ── r454 口径（用户拍板，别再改回按整理范围筛）─────────────────────
 * 点进任意一份清单，顶部小字是 `CollectionScreen` 的 `${entries.size} 项` 与
 * `CollectionPages` 的「这 N 项…」，两者都来自 `vm.currentBacklog` 的**全量 items**。
 * 以前这里再用 [CleanupScope] 的 timeOk/typeOk 筛一遍，于是出现
 * 「瓦片 20 项 / 点进去 2050 项」的两套数字（真机报障）。
 *
 * 现在四格直接取同一份积压报告的各列表 size，隔离区取实时 listing 的 size；
 * **整理范围只管牌堆，不参与 NAS 清单**。同一份 [NasBacklogCounts] 还喂给
 * 「整理范围页」的四类列表（AlbumCleanupScopePage），所以那边自动同源。
 *
 * [scope] / [nowMillis] 保留在签名里是为了不动 DeckScreen 的调用点，
 * 本函数不再使用它们（r453 的 periods 逻辑一并退役）。
 */
internal fun computeNasBacklogCounts(
    nasEnabled: Boolean,
    report: BacklogReport?,
    quarantineItems: List<QuarantinedItem>,
    quarantineCount: Int,
    showingCachedBacklog: Boolean,
    quarantineCoverPath: String?,
    /** r642：上次扫描快照算出的重复分组（ViewModel 已加载时传入；空集合 = 未盘点）。 */
    duplicateGroups: List<com.tabula.v3.data.repository.NasDuplicatePolicy.Group> = emptyList(),
): NasBacklogCounts? {
    if (!nasEnabled) return null

    val nasOnly = report?.nasOnly.orEmpty()
    val phoneOnly = report?.phoneOnly.orEmpty()
    val sizeMismatch = report?.sizeMismatch.orEmpty()

    // 隔离区：还没加载实时清单时回退持久化计数（避免显示 0），加载后以实时条目数为准。
    val quarantine = if (quarantineItems.isEmpty()) {
        quarantineCount.coerceAtLeast(0)
    } else {
        quarantineItems.size
    }

    return NasBacklogCounts(
        nasOnly = nasOnly.size,
        phoneOnly = phoneOnly.size,
        sizeMismatch = sizeMismatch.size,
        quarantine = quarantine,
        fromCache = showingCachedBacklog,
        fromScan = report != null,
        phoneOnlyCoverUri = newestPhoneImage(phoneOnly)?.uris?.firstOrNull(),
        sizeMismatchCoverUri = newestMismatchImage(sizeMismatch)?.phoneUris?.firstOrNull(),
        nasOnlyCoverPath = newestNasItem(nasOnly)?.paths?.firstOrNull(),
        quarantineCoverPath = quarantineCoverPath,
        // r485：封面候选链——缓存清单可能指向已删/已移走的文件（实测 404），
        // 单条候选会留空白格；这里按时间从新到旧给几条，组件逐个试。
        // r642：重复副本与积压报告无关，取自同一份全树快照的重复分组（每组留一份，只数冗余）。
        duplicateRedundant = com.liangqing.photos.deck.NasDuplicateItems.redundantCount(duplicateGroups),
        duplicateCoverPath = com.liangqing.photos.deck.NasDuplicateItems.coverPath(duplicateGroups),
        nasOnlyCoverPaths = nasOnly
            .sortedByDescending { it.lastModifiedMillis ?: Long.MIN_VALUE }
            .mapNotNull { it.paths.firstOrNull() }
            .distinct()
            .take(NasGalleryRow.COVER_CANDIDATES),
        quarantineCoverPaths = if (quarantineItems.isNotEmpty()) {
            quarantineItems
                .sortedByDescending { it.lastModifiedMillis ?: Long.MIN_VALUE }
                .map { it.path.value }
                .distinct()
                .take(NasGalleryRow.COVER_CANDIDATES)
        } else {
            listOfNotNull(quarantineCoverPath)
        }
    )
}

/**
 * 封面取「清单里最新的一条」（r485，用户报「四瓦片缩略图不会自动刷新」）。
 *
 * ── 为什么不能取第一条 ────────────────────────────────────
 * 积压报告的顺序是 `sortedBy { identity.key }`（`Backlog.kt:149`）——按**身份**排，
 * 与时间无关，而且头部极其稳定：删掉别的照片不改变头部，于是封面看起来「永远同一张」。
 * 真机实证：NAS 独有按 key 的第一条是 `1607243341009.jpeg`（**2020-12 知乎**），
 * 而点进清单页按默认 TIME_NEWEST 排序的第一张是 **2026-10-30** 的扫描件
 * ⇒ 瓦片封面既「不刷新」又「和点进去看到的第一张不是同一张」。
 *
 * 改成取 `maxBy(lastModified/takenAt/time)` 后：
 * ① 与清单页（默认 `CollectionSort.TIME_NEWEST`）第一张同口径；
 * ② 内容一变（新增/删掉最新那张）封面立刻跟着变 —— 这才是"自动刷新"。
 * 时间全为 null 时退回原来的第一条，保证永远有封面可选。
 */
private fun newestNasItem(items: List<com.liangqing.photos.sync.NasOnlyItem>) =
    items.maxByOrNull { it.lastModifiedMillis ?: Long.MIN_VALUE }
        ?: items.firstOrNull()

private fun newestPhoneImage(items: List<com.liangqing.photos.sync.PhoneOnlyItem>) = items
    .filter { it.mediaType == com.liangqing.photos.sync.MediaType.IMAGE }
    .let { images -> images.maxByOrNull { it.takenAtMillis ?: Long.MIN_VALUE } ?: images.firstOrNull() }

private fun newestMismatchImage(items: List<com.liangqing.photos.sync.SizeMismatchItem>) = items
    .filter { !it.isVideo }
    .let { images -> images.maxByOrNull { it.timeMillis ?: Long.MIN_VALUE } ?: images.firstOrNull() }
