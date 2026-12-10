package com.tabula.v3.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * r793：圆角语义令牌（`docs/GLASS-EDGE-CHECKLIST.md` G-06 策略表的代码落地）。
 *
 * 收边时发现全 App 有 5 档圆角数：12dp / 14dp / 22dp / 100dp / Rectangle，看起来像"五套语言"，
 * 但拆开看只有三种语义 —— **胶囊**（半径=半高）、**圆角方**（有意留方感）、**全宽贴边**。
 * 缺的不是统一，是把魔法数命名成规则。
 *
 * 用户 r793 拍板：胶囊 #2 与提示胶囊 #3 改 `Pill`（像素不变），chip 保留 14dp，顶栏保留 12dp。
 *
 * ⚠️ `Pill` 用 `CircleShape`（百分比 50%），而不是「半径比半高还大」的 100dp 哨兵写法：
 * 后者虽然视觉上会被裁成胶囊，但语义靠猜；前者由 min 边钳死，与容器高度无关。
 */
object GlassShape {
    /** 胶囊：底部两枚胶囊、查看器提示胶囊、胶囊内的 thumb。半径钳到半高，与容器高度无关。 */
    val Pill: Shape = CircleShape

    /** 44dp 圆角方（顶栏图标底块）：r=12 有意小于半高 22，保留"方"的手感，不参与胶囊化。 */
    // r951（Native）：顶栏动作一律 44pt 玻璃**圆**（上游硬规则「toolbar actions are 44pt glass circles」）。
    val IconButton: Shape = CircleShape

    /** 全宽贴边条（图库顶栏、页码条）：贴着屏幕边，不做圆角。 */
    val FullBleed: Shape = RectangleShape

    /**
     * 同心规则（HIG G5）：内层元素从外容器内缩 [inset] 时，内圆角 = 外圆角 − inset。
     * 当前唯一嵌套是 ModeToggle 的 thumb-in-capsule（两者都 Pill，天然满足），留此函数备用。
     */
    fun concentric(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(0.dp)
}
