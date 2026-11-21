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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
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
    /**
     * r484：录制节点的 [LayoutCoordinates]。给了就**优先**用它算相对偏移，忽略 [layerOrigin]。
     *
     * 为什么必须给：前台页入场动画是 `graphicsLayer { translationX = 1200px }` 这类
     * 绘制期变换，`positionInRoot()` 会把它算进去，而动画结束后不再触发布局 ⇒
     * `onGloballyPositioned` 不再回调，原点永久停在错值（相册页实测 x=1667，屏宽 1200），
     * 玻璃采到空白，看起来就是「透明 + 一圈描边」。
     * 相对偏移由 `localPositionOf` 求得，公共祖先的平移被抵消，与动画无关。
     */
    layerCoordinates: LayoutCoordinates? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(100.dp),
    /** r483：26dp → **14dp**。26dp 在三倍屏是 78px 高斯半径，≈ 半个胶囊高，
     *  背后内容被拌成均匀色块 ⇒ 读作毛玻璃而不是液态玻璃。14dp 仍属「玻璃」区间
     *  （8~20dp），保留可辨认的色块与明暗走向。 */
    blurRadius: Dp = 14.dp,
    /**
     * r483 / iOS 27 lensing：边缘折射强度（px 内移量）。0 = 关闭。
     * 这一圈「把背后内容推弯」才是 Liquid Glass 与毛玻璃的分界，见 [refractionRenderEffect]。
     */
    refractionStrength: Dp = 7.dp,
    /** 染色：0.04~0.10 通透；>0.16 变白卡。iOS 27 滑块右端才走到 fully tinted。 */
    tint: Color = Color.White.copy(alpha = 0.08f),
    /**
     * r487 / N7：可读性磨砂底。垫在「已模糊的采样内容」之上、玻璃染色之下 ——
     * 只加在真 backdrop 分支（AdaptiveGlass 兜底本来就有不透明底）。
     * 玻璃压在高对比照片上时，0.08 染色挡不住背后文字轮廓，胶囊文字会与内容叠读；
     * 这层底把对比度托住，同时保留背后色块的明暗走向（不是把玻璃盖成白卡）。
     * 传 [Color.Unspecified] 关闭。
     */
    legibilityColor: Color = Color.Unspecified,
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
    // r483：折射要 AGSL（API 33+）；低于此版本或强度为 0 时只做模糊，绝不黑块/崩溃。
    val useRefraction = useRealBackdrop &&
        LiquidGlassCapability.canShader && refractionStrength > 0.dp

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
    // r484：自身 LayoutCoordinates —— 与录制节点求相对偏移用。
    var selfCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    /**
     * r484：玻璃原点在「录制层坐标系」里的位置（px）。
     *
     * 优先 `localPositionOf`（相对量，公共祖先的平移——包括入场动画的
     * `graphicsLayer.translationX`——两两抵消）；拿不到坐标才退回 root 差值。
     * 只在绘制期调用，读的是当前值，不会因为「位置变了但没重组合」而失准。
     */
    fun sampleOffsetPx(): Offset {
        val lc = layerCoordinates
        val sc = selfCoords
        return if (lc != null && sc != null && lc.isAttached && sc.isAttached) {
            runCatching { lc.localPositionOf(sc, Offset.Zero) }.getOrNull()
                ?: (origin - layerOrigin)
        } else {
            origin - layerOrigin
        }
    }

    Box(modifier = modifier.onGloballyPositioned {
        origin = it.positionInRoot()
        selfCoords = it
    }) {

        if (useRealBackdrop) {
            // ── 采样层：把整张 layer 按负偏移画进来，由 clip 切出自己这一块 ──
            // r483：两层嵌套 —— 内层做**边缘折射**（对原始内容做 UV 位移），
            // 外层做**高斯模糊**（把折过的画面一起糊）。
            // ⚠️ 顺序不能反：shader 放外层会绕过内层模糊（"content" 绑原始输入），
            // 玻璃会退化成「没糊的透明片」，r483 真机踩到过。
            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
            ) {
                val wPx = constraints.maxWidth.toFloat()
                val hPx = constraints.maxHeight.toFloat()
                val strengthPx = with(density) { refractionStrength.toPx() }
                val refractionEffect = remember(wPx, hPx, strengthPx, useRefraction) {
                    if (useRefraction) refractionRenderEffect(wPx, hPx, strengthPx) else null
                }
                val blurEffect = remember(blurPx) {
                    runCatching {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    }.getOrNull()
                }
                /**
                 * r487：模糊必须与 [drawLayer] 在**同一个 graphicsLayer 节点**上。
                 *
                 * 以前是「外层 blur / 内层 shader / 最内层 drawLayer」三层嵌套：子节点里的
                 * GraphicsLayer 会被单独合成，外层 renderEffect 采不到它的内容 ⇒ 真机上
                 * 胶囊内背后截图的文字**依然清晰**，只是被 r487 的磨砂底冲淡，用户仍在报
                 * 「玻璃没有模糊、能清晰看到下面的内容」。
                 *
                 * 现在用 createChainEffect 把两者串成一条链，挂在绘制节点本身：
                 * renderEffect 直接作用于 drawLayer 的输出，不再被子层绕过。
                 *
                 * r685 链序修正（对标 Kyant0 官方序 color filter ⇒ blur ⇒ **lens**）：
                 * chain(outer=refraction, inner=blur) = 先高斯模糊、后边缘折射+色散。
                 * 原来的 chain(outer=blur, inner=refraction) 是「先折射再模糊」——r685 刚补的
                 * 色散 RGB 分离（±2.5dp）随后被 14-18dp 高斯模糊**整段抹平**，用户真机实锤
                 * 「没看到彩虹色」。折射放外层后，弯曲与色散作用在已模糊内容的边缘，
                 * 清晰可见；r483 的「shader 外层绕过模糊」坑前提已变——当时 blur 在子节点
                 * GraphicsLayer 上，现在 blur 也在同一 chain 里。
                 */
                val composeEffect = remember(blurEffect, refractionEffect) {
                    val chained = when {
                        blurEffect == null -> refractionEffect
                        refractionEffect == null -> blurEffect
                        else -> RenderEffect.createChainEffect(refractionEffect, blurEffect)
                    }
                    runCatching { chained?.asComposeRenderEffect() }.getOrNull()
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { renderEffect = composeEffect }
                        // r484：偏移在**绘制期**算，优先「相对录制节点」的值；
                        // 相对偏移让入场动画的 graphicsLayer.translationX 自动抵消。
                        .drawWithContent {
                            val rel = sampleOffsetPx()
                            translate(-rel.x, -rel.y) {
                                this@drawWithContent.drawLayer(layer!!)
                            }
                        }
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
                // r487 / N7：先垫磨砂底托住文字对比度，再叠玻璃染色与高光。
                // 顺序不能反：染色/高光在上才读得出「玻璃」而不是「一块白药丸」。
                .then(
                    if (legibilityColor != Color.Unspecified) Modifier.background(legibilityColor)
                    else Modifier
                )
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
