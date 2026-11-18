package com.liangqing.photos.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import kotlinx.coroutines.Job

/**
 * r610：[CollectionScreen] 的本地状态容器。
 *
 * `var x by remember { mutableStateOf(...) }` 每个都占一个寄存器（状态对象本身），
 * 这个页面原来有 13 个，加 13 个参数与 510 行函数体就顶到 185/255。
 * 收进一个 @Stable 对象后，函数作用域里只剩 `local` 一个引用。
 *
 * 口径同 r605 的 DeckLocalState / AlbumLocalState：字段一律 `by mutableStateOf`，
 * 初值由调用方在 `remember { }` 里传进来（四个偏好项要读 AppPreferences）。
 */
@Stable
internal class CollectionLocalState(
    initialMode: MediaViewMode,
    initialColumns: Int,
    initialGroupPeriod: com.tabula.v3.ui.screens.GalleryGrouping.Period,
    initialSort: CollectionSort,
) {
    var mode by mutableStateOf(initialMode)
    var columns by mutableIntStateOf(initialColumns)
    var searchActive by mutableStateOf(false)
    var searchText by mutableStateOf("")
    var filter by mutableStateOf(CollectionFilter())
    var groupPeriod by mutableStateOf(initialGroupPeriod)
    var sort by mutableStateOf(initialSort)
    var selectionMode by mutableStateOf(false)
    var selected by mutableStateOf(setOf<String>())
    var scrollInfoVisible by mutableStateOf(false)
    var scrollInfoHideJob by mutableStateOf<Job?>(null)
    var scrubLines by mutableStateOf<List<String>>(emptyList())
    var contentCoords by mutableStateOf<LayoutCoordinates?>(null)
}
