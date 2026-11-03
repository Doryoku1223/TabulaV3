package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.Album

/**
 * 牌堆主函数签名「图集操作回调」参数组（r145，主函数寄存器手术第五轮）。
 * 同步入口、隐藏/屏蔽图集的回调——纯回调无状态。
 * （曾有 lastAlbumActionName 字段：调用方从未填充、也无人读取，r158 删除。）
 */
data class DeckAlbumOpsArgs(
    val onSyncClick: () -> Unit = {},
    val onHideAlbum: ((Album) -> Unit)? = null,
    val onExcludeAlbum: ((Album, Boolean) -> Unit)? = null,
    val isAlbumExcluded: ((Album) -> Boolean)? = null
)
