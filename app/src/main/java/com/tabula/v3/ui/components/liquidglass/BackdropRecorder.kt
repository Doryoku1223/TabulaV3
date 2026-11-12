package com.tabula.v3.ui.components.liquidglass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize

/**
 * 把本节点的绘制结果录进 [layer]（r449）。
 *
 * 抽成扩展函数是**为了压寄存器**：`DeckScreen` 是巨型 Composable，
 * 把 `record { }` 内联进去会让它的 registers 越过 255 —— 表现是启动即
 * `java.lang.VerifyError: Verifier rejected class DeckScreenKt`，且**没有**
 * Java FATAL 栈以外任何线索（r449 真实踩到）。抽成一个函数调用后主函数只多一个 invoke。
 *
 * 用法（玻璃层必须与本节点**互为兄弟**，绝不能在被录制的子树里）：
 * ```
 * Box {
 *     Box(Modifier.recordBackdrop(layer)) { Background() }
 *     BackdropGlassSurface(layer = layer) { ... }
 * }
 * ```
 */
fun Modifier.recordBackdrop(layer: GraphicsLayer): Modifier = this.drawWithContent {
    layer.record(
        density = this,
        layoutDirection = layoutDirection,
        size = IntSize(size.width.toInt(), size.height.toInt())
    ) {
        this@drawWithContent.drawContent()
    }
    drawLayer(layer)
}
