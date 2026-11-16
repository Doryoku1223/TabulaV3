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
    val albumCleanupInfos: List<AlbumCleanupInfo> = emptyList(),
    /**
     * r555：图库顶栏放大镜 → 全库照片搜索页。
     *
     * 走参数组而不是给 DeckScreen 加直参：主函数寄存器已 218，多一个实参就多一份风险
     * （r449 VerifyError 的教训）。**调用方必须真填**——空实现会让放大镜点了没反应，
     * 这正是 r157 那类事故的形态（参数组字段恒默认值）。MainActivity 唯一构造点已填。
     */
    val onNavigateToSearch: () -> Unit = {},
    /**
     * r577：收藏瓦片（手机图集最后面）。虚拟相册 + 封面（最新收藏照片）+ 点击跳转——
     * 走参数组：DeckScreen/AlbumsGridContent 都是参数打包区，主函数寄存器余量薄。
     */
    val favoritesAlbum: Album? = null,
    val favoritesCover: com.tabula.v3.data.model.ImageFile? = null,
    val onFavoritesClick: () -> Unit = {},
    /** r578：往年今天条数与入口跳转（图库顶卡）。 */
    val memoriesCount: Int = 0,
    val onMemoriesClick: () -> Unit = {}
)
// 注：本组曾含 onReloadAlbums / pinnedRefreshKey 两字段（r143 打包时引入），
// 但调用方从未填充、DeckScreen 也误读这份恒默认值的拷贝，导致「取出图集」不即时刷新、
// 下拉刷新与整理范围入口的相册重读空转（r157 修复改回直参）。字段已删，别再往回加——
// 这两个信号走 DeckScreen 直参（MainActivity:1174-1176）。
