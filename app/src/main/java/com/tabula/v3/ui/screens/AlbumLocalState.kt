package com.tabula.v3.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionSort
import com.liangqing.photos.ui.MediaViewMode
import kotlinx.coroutines.Job

/**
 * r605：[AlbumContentView] 的本地 UI 状态。
 *
 * 每个 `var x by remember { mutableStateOf(...) }` 在 dex 里约占两个寄存器（状态值 + setter）。
 * 这个函数有几十个，逼近 ART 的 255 上限；收进一个 @Stable 容器后函数作用域只剩一个引用。
 * 依赖 preferences / 参数的几个仍留在函数里（初始值来自外部，无参构造绕不进去）。
 * r628：r605 的「绕不进去」已破——r615 先例（初值进构造参），groupPeriod/viewMode/
 * gridColumns/sort 四个偏好态收进容器（构造参带默认值，旧无参构造调用点不受影响）。
 */
@Stable
internal class AlbumLocalState(
    initialGroupPeriod: GalleryGrouping.Period = GalleryGrouping.Period.NONE,
    initialViewMode: MediaViewMode = MediaViewMode.GRID,
    initialGridColumns: Int = 3,
    initialSort: CollectionSort = CollectionSort.TIME_NEWEST,
) {
    var showMenu by mutableStateOf(false)
    var filter by mutableStateOf(CollectionFilter())
    var timelineMonth by mutableStateOf<java.time.YearMonth?>(null)
    var searchActive by mutableStateOf(false)
    var searchText by mutableStateOf("")
    var pendingZoom by mutableFloatStateOf(1f)
    // r628：偏好四态收进容器（groupPeriod/viewMode/gridColumns/sort）。
    var groupPeriod by mutableStateOf(initialGroupPeriod)
    var viewMode by mutableStateOf(initialViewMode)
    var gridColumns by mutableIntStateOf(initialGridColumns)
    var sort by mutableStateOf(initialSort)
    var pipeline by mutableStateOf(AlbumPipelineCache())
    var debouncedSearchText by mutableStateOf("")
    var ocrHitKeys by mutableStateOf(emptySet<String>())
    var visionHitKeys by mutableStateOf(emptySet<String>())
    var placeLabels by mutableStateOf<Map<String, String>>(emptyMap())
    var placeIndexProgress by mutableStateOf<Pair<Int, Int>?>(null)
    var isSelectionMode by mutableStateOf(false)
    var scrollInfoVisible by mutableStateOf(false)
    var scrollInfoHideJob by mutableStateOf<kotlinx.coroutines.Job?>(null)
    var placeLookupMonth by mutableStateOf<Int?>(null)
    var scrubLines by mutableStateOf<List<String>>(emptyList())
    var selectedImageIds by mutableStateOf(setOf<String>())
    var showAlbumPicker by mutableStateOf(false)
    var isCopyMode by mutableStateOf(false)
    var showHideConfirm by mutableStateOf(false)
    var showDeleteImagesConfirm by mutableStateOf(false)
    var listOrigin by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    var gridOrigin by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    var listCoords by mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null)
    var gridCoords by mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null)
}
