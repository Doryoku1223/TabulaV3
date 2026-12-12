package com.liangqing.photos.ui

import androidx.compose.ui.graphics.Color
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqSurfaceTone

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
    val outlined: Boolean,
    /**
     * r640（用户报障⑩同族）：描边按钮的边框色。null = 用 MaterialTheme 默认
     * （outlineVariant）——浅色液态玻璃主题下它是 19% 透明白，在白玻璃卡上隐形
     * （用户实锤「按上面的内容执行」边框看不清）。SECONDARY 显式给实色。
     */
    val borderColor: Color? = null
)

object NasActionStyle {
    fun spec(kind: NasActionKind, dark: Boolean): NasActionSpec = when (kind) {
        // r681（用户拍板：设置家族主按钮统一蓝色）：原金 PrimaryAction 收进 AccentBlue——
        // 蓝是全 App 交互主流（清单/查看器/搜索/本地索引），金只留品牌时刻（logo/牌堆完成页）。
        NasActionKind.PRIMARY -> NasActionSpec(
            heightDp = 44,
            containerColor = LqColor.AccentBlue,
            contentColor = Color.White,
            outlined = false
        )
        NasActionKind.SECONDARY -> NasActionSpec(
            // r642（用户报障）：46dp 比全 App 的 50dp 按钮矮一截，「保存连接设置 / 按上面的内容执行」
            // 与页面上其它动作看着不像同一套。与 PRIMARY 统一 50dp，只靠实心/描边分主次。
            heightDp = 44,
            // r683 续（用户：「NAS 同步-同步设置里面的按钮没有改到」）：底色原来 Transparent——
            // LqButton.Secondary 浅色已实色化（fillOnCard），NAS 这套必须同值才统一：
            // 浅色 #F2F2F7 实色次级填充（白卡上可见），深色白 6% 叠深卡。
            containerColor = if (dark) Color.White.copy(alpha = 0.06f) else LqColor.fillOnCard(false),
            contentColor = if (dark) Color.White else LqColor.OnPrimaryAction,
            outlined = true,
            // r640：浅色实色灰边（与 r640 开关闭态 E9E9EB 同语言）；深色透明白在暗底已可辨。
            borderColor = if (dark) Color.White.copy(alpha = 0.30f) else LqSurfaceTone.Stroke.copy(alpha = 0.75f)
        )
        NasActionKind.TEXT -> NasActionSpec(
            heightDp = 0,
            containerColor = Color.Transparent,
            contentColor = LqColor.AccentBlue,
            outlined = false
        )
    }
}
