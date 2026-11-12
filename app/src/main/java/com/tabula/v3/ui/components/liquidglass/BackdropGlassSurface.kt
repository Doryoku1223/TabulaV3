package com.tabula.v3.ui.components.liquidglass

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 真 backdrop 玻璃面（r449）。
 *
 * ── 解决什么问题 ────────────────────────────────────────────
 * `IosLiquidGlass` 的 `background` 插槽要求「背景与玻璃同尺寸」，所以只能用在
 * 「背景已知」的地方。而**浮层控件**（底部胶囊 / 顶栏）浮在滚动内容上，
 * 拿不到背后那份内容 ⇒ 以前只能退化成半透明白卡。
 *
 * 本组件改为：调用方事先把**背景内容**录进一个 [GraphicsLayer]（玻璃本身不在
 * 那个子树里），这里按自身在屏幕上的位置，把整张 layer「负偏移后画进来」，
 * 再用外层 `clip` 只露出自己那块，配合 `renderEffect` 高斯模糊 ⇒ 等价于
 * 「采样我背后的内容并模糊」。
 *
 * ── 红线 ────────────────────────────────────────────────────
 * **玻璃绝不能出现在被录制的子树里**。否则它采样到自己 ⇒ 视觉递归
 * （画面糊成一团），更严重时触发 r427 那次的自引用崩溃。正确结构是
 * 「背景层」与「玻璃层」**互为兄弟节点**：
 * ```
 * Box {
 *     Box(Modifier.drawWithContent { layer.record { drawContent() }; drawLayer(layer) }) {
 *         BackgroundContent()
 *     }
 *     BackdropGlassSurface(layer = layer, layerOrigin = ...) { 胶囊内容 }
 * }
 * ```
 *
 * ── 性能 ────────────────────────────────────────────────────
 * 模糊作用在「裁剪后的可见区域」，但 `drawLayer` 画的是整张 layer。
 * 面积小（胶囊）代价可控；全宽条（顶栏）需实测帧率。
 */
@Composable
fun BackdropGlassSurface(
    /** 已录制好背景内容的层；其原点须与 [layerOrigin] 一致。 */
    layer: GraphicsLayer?,
    /** 录制层左上角在 root 坐标系里的位置（全屏层传 Offset.Zero）。 */
    layerOrigin: Offset = Offset.Zero,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(100.dp),
    /** r451 / iOS 27 N3：更强的内容扩散（20dp → 26dp；>28dp 会读成磨砂塑料）。 */
    blurRadius: Dp = 26.dp,
    /** 染色：0.04~0.10 通透；>0.16 变白卡。iOS 27 滑块右端才走到 fully tinted。 */
    tint: Color = Color.White.copy(alpha = 0.08f),
    /** 自下而上的柔光，出「玻璃厚度」。 */
    highlightBrush: Brush? = null,
    /** r451 / iOS 27 N4：更亮的 specular 高光边（画在暗边内侧）。 */
    borderColor: Color = Color.White.copy(alpha = 0.70f),
    borderWidth: Dp = 0.8.dp,
    /** r451 / iOS 27 N4：暗化边缘 —— 与亮高光一起把玻璃与背后内容分开。 */
    darkEdgeColor: Color = Color.Black.copy(alpha = 0.22f),
    darkEdgeWidth: Dp = 1.8.dp,
    /**
     * r460 / iOS 27 N11「小玻璃随底下内容翻明暗」：开启后首绘采样 layer 平均亮度，
     * **翻转 tint 的色相**（背后内容偏亮 → 深烟熏；偏暗 → 白玻璃）——玻璃在两种
     * 内容上都可见。alpha 仍由调用方 tint/强度滑块控制（N5 与 N11 共存映射）。
     * 采样只在首绘做一次（全层 toBitmap 缩 32×32 求 luma，成本一次性），滚动不跟踪。
     */
    adaptiveTint: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val density = LocalDensity.current
    val blurPx = with(density) { blurRadius.toPx() }
    val useRealBackdrop = layer != null && LiquidGlassCapability.canBlur

    // r460 / N11：背后内容平均亮度（0~1；null = 未判定，用调用方 tint 原样）。
    var contentLuma by remember { mutableStateOf<Float?>(null) }
    androidx.compose.runtime.LaunchedEffect(layer, adaptiveTint) {
        if (!adaptiveTint || layer == null) return@LaunchedEffect
        val luma = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                // 全层缩到 32×32 再求 luma：Canvas.drawLayer 把录制层按比例画进小位图。
                val small = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.RGB_565)
                val canvas = android.graphics.Canvas(small)
                val drawScope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
                val density = androidx.compose.ui.unit.Density(1f)
                val layoutDir = androidx.compose.ui.unit.LayoutDirection.Ltr
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDir,
                    canvas = androidx.compose.ui.graphics.Canvas(canvas),
                    size = androidx.compose.ui.geometry.Size(32f, 32f)
                ) {
                    drawLayer(layer)
                }
                var sum = 0f
                for (y in 0 until 32) for (x in 0 until 32) {
                    val c = small.getPixel(x, y)
                    sum += (0.299f * android.graphics.Color.red(c) +
                        0.587f * android.graphics.Color.green(c) +
                        0.114f * android.graphics.Color.blue(c)) / 255f
                }
                small.recycle()
                sum / (32f * 32f)
            }.getOrNull()
        }
        contentLuma = luma ?: return@LaunchedEffect
    }

    var origin by remember { mutableStateOf(Offset.Zero) }

    Box(modifier = modifier.onGloballyPositioned { origin = it.positionInRoot() }) {

        if (useRealBackdrop) {
            // ── 采样层：把整张 layer 按负偏移画进来，由 clip 切出自己这一块 ──
            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .graphicsLayer {
                        renderEffect = runCatching {
                            RenderEffect.createBlurEffect(
                                blurPx, blurPx, Shader.TileMode.CLAMP
                            ).asComposeRenderEffect()
                        }.getOrNull()
                    }
            ) {
                val dx = with(density) { (origin.x - layerOrigin.x).toDp() }
                val dy = with(density) { (origin.y - layerOrigin.y).toDp() }
                // layer 尺寸未知（录制时才知道），这里用「足够大」——按需覆盖到自身即可：
                // 只要负偏移后 layer 的可见区域铺满自己，裁掉的部分不影响结果。
                val w = with(density) { (origin.x - layerOrigin.x + constraints.maxWidth).toDp() }
                val h = with(density) { (origin.y - layerOrigin.y + constraints.maxHeight).toDp() }

                Box(
                    modifier = Modifier
                        .size(width = w, height = h)
                        .offset(x = -dx, y = -dy)
                        .drawWithContent { drawLayer(layer!!) }
                )
            }
        }

        // ── 面层：染色 + 上缘柔光 + 细边 ──
        // r460 / N11：背后内容偏亮 → 深烟熏玻璃才可见；偏暗 → 白玻璃。
        // alpha 沿用调用方 tint（强度滑块 N5），只翻转色相。
        val luma = contentLuma
        val effectiveTint = when {
            luma == null -> tint
            luma > 0.6f -> tint.copy(red = 0f, green = 0f, blue = 0f)
            luma < 0.3f -> tint.copy(red = 1f, green = 1f, blue = 1f)
            else -> tint
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(effectiveTint)
                .then(
                    if (highlightBrush != null) Modifier.background(highlightBrush)
                    else Modifier
                )
                // r451 / iOS 27 N4：先画较宽的暗化边缘，再在其内侧压一道更亮的
                // specular 高光边 —— 两者叠加才是 iOS 27「更清晰的分离度」；
                // 只有白亮边（r450）在浅色底上会读成一块普通白卡。
                .border(width = darkEdgeWidth, color = darkEdgeColor, shape = shape)
                .border(width = borderWidth, color = borderColor, shape = shape)
        )

        content()
    }
}
