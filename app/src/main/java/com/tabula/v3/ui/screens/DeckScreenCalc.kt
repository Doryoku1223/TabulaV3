// task: deck-split
package com.tabula.v3.ui.screens

import com.liangqing.photos.deck.DeckItem
import com.liangqing.photos.deck.DeckMedia
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.data.model.TimePreset

/**
 * task: deck-split —— DeckScreen.kt 减重第一刀：只搬「不碰手势 / 动画 / 图形层」的纯计算。
 *
 * 为什么停在三个函数：DeckScreenContent 是个 2.1k 行的巨型 @Composable，但真正的手势本体
 * 不在这里 —— 卡片拖拽在 CardStack.kt 的 SwipeableCardStackContent 里，本文件只剩
 * 「状态机 + 回调接线 + 布局骨架」，每一块都攥着 DeckLocalState 的写回，抽出去只是把
 * 耦合换个位置（与 MainActivity/TabulaApp 的结论同型）。真机滑过一轮之前不再往下切。
 *
 * 这几个函数无 Compose 状态、无副作用、无 Context，可直接单测。
 */

/** 从 content:// URI 末段取 MediaStore 数字 id（跨 authority 也稳）。 */
private fun mediaStoreIdOf(raw: String): String? =
    raw.substringAfterLast('/').substringBefore('?')
        .takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

/**
 * r725/r774：NAS 清单条目 → 统一牌堆条目。
 *
 * r725（用户拍板「手机独有就是手机里的照片，直接用手机牌堆那一套」）：PHONE_ONLY 条目
 * 不再包成 NAS 条目绕远端缩略图管线（图要重新发明、宽高要实测回调、撤销要桥接）——
 * 直接映射 DeckItem.Local：ImageCard 渲染、宽高列自适应、HDR/动图徽章、延迟提交撤销
 * 全走手机链。映射失败（图库已变）回退 DeckItem.Nas。
 *
 * r774（用户报障「手机独有牌堆下滑没法归类」）：必须匹配成 DeckItem.Local 才能开下滑归类
 * （NasDeckScreen 的 enableDownSwipeClassify 只看 DeckItem.Local）。以前只比
 * `img.key == media.key`（name@size，恒不等）或 `phoneUris == img.key`（content-uri，
 * authority 一带不同就失配）⇒ 匹配失败退化 Nas ⇒ 归类被关。所以这里有三段兜底：
 * 身份键 → 手机 URI → MediaStore 数字 id。
 */
internal fun nasBacklogToDeckItems(
    nasItems: List<DeckMedia>,
    allImages: List<ImageFile>
): List<DeckItem> = nasItems.map { media ->
    if (media.source == com.liangqing.photos.deck.DeckSource.PHONE_ONLY) {
        val matched = allImages.firstOrNull { img ->
            img.key == media.key ||
                media.phoneUris.any { it == img.key } ||
                media.phoneUris.any { mediaStoreIdOf(it) == img.id.toString() }
        }
        if (matched != null) com.liangqing.photos.deck.DeckItem.Local(matched)
        else com.liangqing.photos.deck.DeckItem.Nas(media)
    } else {
        com.liangqing.photos.deck.DeckItem.Nas(media)
    }
}

/**
 * r222：整理范围的持久化恢复——冷启动从 prefs 里那段 `year|month|lo|hi;...` 还原。
 * 解析不出任何一段就退回默认（全局）范围。
 */
internal fun restoreCleanupScope(raw: String?): CleanupScope {
    val restored = TimePeriod.deserialize(raw)
    return if (restored.isEmpty()) CleanupScope()
    else CleanupScope(time = TimePreset.RANGE, periods = restored)
}

/**
 * U6：当前照片已经属于哪些图集 —— 图集选择弹层的行上打勾用，防重复归类。
 * 判据是「目录名 ↔ 图集路径末段」（MediaStore 的 bucket 就是目录末段，同一口径）。
 */
internal fun albumsContainingBucket(albums: List<Album>, bucketDisplayName: String?): Set<String> {
    val bucket = bucketDisplayName
    return if (bucket.isNullOrEmpty()) {
        emptySet()
    } else {
        albums.filter { it.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') == bucket }
            .map { it.id }
            .toSet()
    }
}
