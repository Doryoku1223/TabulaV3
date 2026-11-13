package com.tabula.v3.ui.components.liquidglass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
fun Modifier.recordBackdrop(
    layer: GraphicsLayer,
    /**
     * r483：录制节点在 root 坐标系里的原点回调。
     *
     * ⚠️ **必需**，除非录制节点真的位于 root 的 (0,0)。`BackdropGlassSurface` 靠
     * 「玻璃自身 origin − 录制层 origin」算采样偏移；不给这个值就会当成 0。
     * 真机实证：相册页（横向分页）里玻璃 origin.x=1667、屏幕宽只有 1200，
     * 偏移错位一整个页宽 ⇒ 采到空白，玻璃退化成「透明 + 一圈描边」，
     * 看起来完全没有模糊（r483 量到胶囊内外锐度相同）。
     */
    onOrigin: ((androidx.compose.ui.geometry.Offset) -> Unit)? = null,
    /**
     * r484：把本节点的 [LayoutCoordinates] 交给玻璃——**比 [onOrigin] 可靠**。
     *
     * 根因：前台页进入动画用 `graphicsLayer { translationX = ... }`，这是绘制期变换，
     * `positionInRoot()` 会把它算进去；动画结束后不再触发布局，`onGloballyPositioned`
     * 也就不会再回调 ⇒ 录到的原点是「滑动过程中」的 1667（屏宽只有 1200），永久错位。
     * 改为让玻璃用 `layerCoords.localPositionOf(glassCoords, …)` 求**相对偏移**，
     * 两者的公共祖先平移（含 layer 平移）自动抵消，与动画无关。
     */
    onCoordinates: ((LayoutCoordinates) -> Unit)? = null
): Modifier = this
    .then(
        if (onOrigin != null) {
            Modifier.onGloballyPositioned { onOrigin(it.positionInRoot()) }
        } else Modifier
    )
    .then(
        if (onCoordinates != null) {
            Modifier.onGloballyPositioned { onCoordinates(it) }
        } else Modifier
    )
    .drawWithContent {
    // r479：同层重入守卫。同一 layer 的 recordBackdrop 若被嵌套执行（调用方把带
    // recordBackdrop 的 modifier 同时挂到了父子两个节点——r479 真机实锤 MediaBrowser
    // modifier 三处复用），内层 beginRecording 会抛
    // IllegalStateException: Recording currently in progress 直接崩进程。
    // 守卫下内层跳过录制直绘内容：外层已录下同一份内容，玻璃采样不受影响。
    if (!recordingLayers.get().add(layer)) {
        drawContent()
        return@drawWithContent
    }
    try {
        layer.record(
            density = this,
            layoutDirection = layoutDirection,
            size = IntSize(size.width.toInt(), size.height.toInt())
        ) {
            this@drawWithContent.drawContent()
        }
        drawLayer(layer)
    } finally {
        recordingLayers.get().remove(layer)
    }
}

/** 本帧正在录制的 GraphicsLayer（按线程隔离，绘制只在主线程，防御用）。 */
private val recordingLayers = object : ThreadLocal<MutableSet<GraphicsLayer>>() {
    override fun initialValue(): MutableSet<GraphicsLayer> = mutableSetOf()
}
