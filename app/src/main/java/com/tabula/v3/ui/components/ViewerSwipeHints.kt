package com.tabula.v3.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.TabulaColors

/**
 * r304（用户 2026-11-09 拍板）：查看器上下滑提示条的**文案 / 配色 / 图标**参数化。
 *
 * 此前两份文案写死在 `SwipeableViewerOverlay` 里（「松手移入回收站」「松手选择图集归类」），
 * 远端三页（NAS 独有 / 大小不同 / 隔离区）因此一条提示都画不出来 —— 上滑隔离、下滑忽略、
 * 上滑彻底删除、下滑还原，四个动作跟「回收站 / 图集归类」根本不是一回事。
 *
 * 语义（用户原话「NAS 独有 … 向上隔离、向下恢复；隔离区向上删除、向下还原；大小不同同理」
 * ＋ 2026-11-09 追问后拍板「下滑 = 忽略/放行」）：
 * - 本机页：上滑移入回收站（可撤销）／下滑归类到图集
 * - NAS 独有、大小不同：上滑移入隔离区（可还原）／下滑忽略（NAS 同步页可「恢复」忽略名单）
 * - 隔离区：上滑标记待删（r358 起纳入延迟提交，用户 21:1x 拍板推翻 r304 松手即删）／下滑还原
 */
data class ViewerSwipeHints(
    /** 上滑提示。 */
    val upText: String,
    val upTint: Color,
    val upIcon: ImageVector,
    /** 下滑提示。 */
    val downText: String,
    val downTint: Color,
    val downIcon: ImageVector
) {
    companion object {
        /** 本机页（相册 / 回收站 / 手机独有）：与 r179 起的老观感逐像素一致。 */
        val Local = ViewerSwipeHints(
            upText = "松手移入回收站",
            upTint = Color(0xFF34C759),
            upIcon = Icons.Filled.Delete,
            downText = "松手选择图集归类",
            downTint = LqColor.AccentBlue,
            downIcon = Icons.Filled.Create
        )

        /** NAS 独有 / 大小不同：上滑隔离、下滑忽略。 */
        val NasQuarantine = ViewerSwipeHints(
            upText = "松手移入隔离区",
            upTint = TabulaColors.EyeGold,
            upIcon = Icons.Outlined.Inventory2,
            downText = "松手忽略这一项",
            downTint = Color(0xFF8E8E93),
            downIcon = Icons.Outlined.Block
        )

        /** 隔离区：上滑标记待删（提交后才真删、不可逆）、下滑还原。 */
        val Quarantine = ViewerSwipeHints(
            upText = "松手标记待删",
            upTint = TabulaColors.DangerRed,
            upIcon = Icons.Filled.Delete,
            downText = "松手下滑还原",
            downTint = LqColor.AccentBlue,
            downIcon = Icons.Outlined.Restore
        )
    }
}
