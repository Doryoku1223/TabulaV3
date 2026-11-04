package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.RecommendMode

/**
 * 牌堆页的两个纯排序/归并函数，从 DeckScreen.kt 抽出（夜间主题 3，r127）。
 *
 * 它们零 Composable 依赖、零状态，抽走后 DeckScreen 本体再减一点寄存器压力
 * （r120 那次 278 寄存器 VerifyError 闪退之后，能挪的纯逻辑都值得挪）。
 * 行为一字未改，全部有单测（DeckAlbumOrderingTest）。
 */

/**
 * 把图集列表分成「直接展示」与「收进其他相册卡」两份。
 *
 * 规则：Tabula 自建图集永远直接展示；系统图集超过阈值后，把小的（且未固定的）
 * 收起来。收纳比例超过上限时逐步调低"小"的门槛，避免一次性把列表收空。
 *
 * @return 第一份 = 保持原排序的展示列表；第二份 = 收进「其他相册」的候选。
 */
internal fun consolidateAlbums(
    visibleAlbums: List<Album>,
    pinnedNames: Set<String>
): Pair<List<Album>, List<Album>> {
    // 区分 Tabula 图集和系统图集
    val tabulaAlbums = visibleAlbums.filter {
        it.systemAlbumPath?.startsWith("Pictures/Tabula/", ignoreCase = true) == true
    }
    val systemAlbums = visibleAlbums.filter {
        it.systemAlbumPath?.startsWith("Pictures/Tabula/", ignoreCase = true) != true
    }

    // 系统图集数量未达到阈值，不收纳
    if (systemAlbums.size <= AppPreferences.OTHER_ALBUMS_TRIGGER_THRESHOLD) {
        return visibleAlbums to emptyList()
    }

    // 按图片数量分组
    var smallThreshold = AppPreferences.OTHER_ALBUMS_SMALL_THRESHOLD
    var candidatesForOther = systemAlbums.filter { album ->
        album.imageCount <= smallThreshold && album.name !in pinnedNames
    }

    // 保护：如果收纳比例超过上限，逐步降低阈值
    while (candidatesForOther.size > (systemAlbums.size * AppPreferences.OTHER_ALBUMS_MAX_RATIO).toInt()
        && smallThreshold > 1
    ) {
        smallThreshold--
        candidatesForOther = systemAlbums.filter { album ->
            album.imageCount <= smallThreshold && album.name !in pinnedNames
        }
    }

    // 如果没有需要收纳的，全部显示
    if (candidatesForOther.isEmpty()) {
        return visibleAlbums to emptyList()
    }

    val otherIds = candidatesForOther.map { it.id }.toSet()
    val displayedSystemAlbums = systemAlbums.filter { it.id !in otherIds }

    // 保持原始排序：Tabula 图集 + 未被收纳的系统图集
    val displayed = visibleAlbums.filter { it.id !in otherIds }
    return displayed to candidatesForOther
}

/**
 * 按推荐模式给待整理照片排序，并截取本批大小。
 * RANDOM_WALK / SIMILAR 走洗牌（调用方持有随机种子语义，这里保持原实现）。
 */
internal fun orderForCleanupMode(images: List<ImageFile>, mode: RecommendMode, batchSize: Int): List<ImageFile> {
    val ordered = when (mode) {
        RecommendMode.DATE_DESC -> images.sortedByDescending { it.dateTaken ?: it.dateModified }
        RecommendMode.DATE_ASC -> images.sortedBy { it.dateTaken ?: it.dateModified }
        RecommendMode.SIZE_DESC -> images.sortedByDescending { it.size }
        RecommendMode.SIZE_ASC -> images.sortedBy { it.size }
        RecommendMode.RANDOM_WALK, RecommendMode.SIMILAR -> images.shuffled()
    }
    return ordered.take(batchSize)
}

/**
 * 图库列表的可见相册过滤（r178，用户报障「相册照片删完相册不消失」）。
 *
 * albums 传入前已按回收站扣减计数（shownAlbums → adjustAlbumCounts），所以
 * imageCount==0 即"可见照片全没了"。规则：
 * - 系统目录相册（bucket）：计数 0 就从图库消失——回收站恢复后计数回来，瓦片自动回来；
 * - 用户自建的 Tabula 图集（Pictures/Tabula/ 前缀）豁免：它是用户亲手建的容器，
 *   删空了也要留着继续归类（新建的空图集也因此不会被藏掉）；
 * - 「显示隐藏图集」开关只管 isHidden，与空不空无关（隐藏的空相册照样显示）。
 */
internal fun galleryVisibleAlbums(albums: List<Album>, showHidden: Boolean): List<Album> =
    albums
        .filter { showHidden || !it.isHidden }
        .filter {
            it.imageCount > 0 ||
                it.systemAlbumPath?.startsWith("Pictures/Tabula/", ignoreCase = true) == true
        }
