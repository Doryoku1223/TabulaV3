package com.tabula.v3.ui.screens

import com.tabula.v3.data.preferences.AlbumCleanupDisplayMode

/**
 * 牌堆「图集清理模式」顶栏的参数包（r141，主函数寄存器手术第二步）：
 * 把 DeckContent 签名里的 9 个清理参数打包——主函数调用点少 8 个实参寄存器。
 * 纯数据 + 两个回调，无状态。
 */
data class DeckCleanupArgs(
    val isAlbumCleanupMode: Boolean = false,
    val albumCleanupName: String? = null,
    val albumCleanupTotalGroups: Int = 0,
    val albumCleanupRemainingGroups: Int = 0,
    val albumCleanupTotalImages: Int = 0,
    val albumCleanupRemainingImages: Int = 0,
    /** r703（用户拍板批次组）：顶栏「共/剩余 X 组」按批次大小换算。 */
    val batchSize: Int = 15,
    val albumCleanupDisplayMode: AlbumCleanupDisplayMode = AlbumCleanupDisplayMode.GROUPS,
    val onAlbumCleanupDisplayModeToggle: (() -> Unit)? = null,
    val onAlbumCleanupClick: (() -> Unit)? = null,
    /** r233：牌堆顶栏「重复照片清理」入口。 */
    val onDuplicateCleanupClick: (() -> Unit)? = null
)
