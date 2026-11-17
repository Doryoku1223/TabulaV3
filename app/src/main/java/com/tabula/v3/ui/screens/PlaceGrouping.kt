package com.tabula.v3.ui.screens

/**
 * r590 按地点分组的纯逻辑：坐标格桶 + 桶标签兜底。
 *
 * 桶粒度 0.05°（约 5km）：同一地点拍的照片落同一桶，每桶只反查一个代表点，
 * 把几千张照片的 Geocoder 调用压到几十次。切组本身走 [GalleryGrouping.cells] 的 PLACE 档。
 */
object PlaceGrouping {

    private const val GRID_DEGREES = 0.05

    /** 坐标 → 桶键（经纬各按 0.05° 取整）。同一桶内的坐标反查一次地名就够。 */
    fun bucketKey(latitude: Double, longitude: Double): String =
        "${Math.round(latitude / GRID_DEGREES)}:${Math.round(longitude / GRID_DEGREES)}"

    /**
     * 单张照片的组标签：无坐标 → [GalleryGrouping.UNKNOWN_PLACE]；
     * 有坐标但桶还没解析出地名 → 退回坐标字符串（与卡片地点的兜底同一口径，不空手）。
     */
    fun labelFor(coordinate: Pair<Double, Double>?, bucketLabels: Map<String, String>): String {
        if (coordinate == null) return GalleryGrouping.UNKNOWN_PLACE
        return bucketLabels[bucketKey(coordinate.first, coordinate.second)]
            ?: com.tabula.v3.data.repository.CardPlaceResolver.formatCoordinates(coordinate.first, coordinate.second)
    }
}
