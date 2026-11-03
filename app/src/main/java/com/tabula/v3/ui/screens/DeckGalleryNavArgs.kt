package com.tabula.v3.ui.screens

import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.data.model.Album


/**
 * 牌堆主函数签名「图库/系统相册导航与清理来源」参数组（r143，主函数寄存器手术第三步）。
 * r141 证实：参数打包直接减**主函数调用点与函数体**的实参寄存器（DeckContent 185→170）。
 */
data class DeckGalleryNavArgs(
    /** 「其他图集」导航 */
    val onNavigateToOtherAlbums: (List<Album>) -> Unit = {},
    val onCleanupSourceImages: () -> Unit = {},
    /** 重新从 MediaStore 读一遍相册列表。整理范围页每次打开都会调。 */
    val onReloadAlbums: () -> Unit = {},
    /** 递增即重读 pinned 集合（偏好层无变更通知，只能靠调用方踢一脚）。 */
    val pinnedRefreshKey: Int = 0,
    val albumCleanupInfos: List<AlbumCleanupInfo> = emptyList()
)
