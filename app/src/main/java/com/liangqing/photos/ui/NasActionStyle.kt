package com.liangqing.photos.ui

import androidx.compose.ui.graphics.Color
import com.tabula.v3.ui.theme.LqColor

/**
 * r266：NAS 同步页的三档按钮规格。
 *
 * 之前这一页有 6 种按钮写法（实心 50 / 描边 46 / 裸描边 / TextButton / 裸 Text+clickable），
 * 高度、容器色、文字色各写各的。这里把「档位 → 参数」收成一张纯函数表，
 * 由 [NasActionStyleTest] 钉住；页面只负责按档位渲染，不再出现颜色字面量。
 */
enum class NasActionKind { PRIMARY, SECONDARY, TEXT }

data class NasActionSpec(
    /** 0 表示不设固定高度，由内容决定。 */
    val heightDp: Int,
    val containerColor: Color,
    val contentColor: Color,
    val outlined: Boolean
)

object NasActionStyle {
    fun spec(kind: NasActionKind, dark: Boolean): NasActionSpec = when (kind) {
        NasActionKind.PRIMARY -> NasActionSpec(
            heightDp = 50,
            containerColor = LqColor.PrimaryAction,
            contentColor = LqColor.OnPrimaryAction,
            outlined = false
        )
        NasActionKind.SECONDARY -> NasActionSpec(
            heightDp = 46,
            containerColor = Color.Transparent,
            contentColor = if (dark) Color.White else LqColor.OnPrimaryAction,
            outlined = true
        )
        NasActionKind.TEXT -> NasActionSpec(
            heightDp = 0,
            containerColor = Color.Transparent,
            contentColor = LqColor.AccentBlue,
            outlined = false
        )
    }
}
