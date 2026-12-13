package com.tabula.v3.ui.components.liquidglass

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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
    // r883：modifier 必须排在"无默认值参数之后、其余有默认值参数之前"（ComposeParamOrder）。
    // 这里原来排在 layerOrigin/layerCoordinates 之后，被 lint 判 Error（并行会话改这个文件时暴露）。
    modifier: Modifier = Modifier,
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
    // r975：原来是 100dp 的绝对圆角——绝对半径会被钳到短边半高，与 [CircleShape] 的 50%
    // 半径逐像素相同；换成它之后这个默认值不再是一个无档位的魔法数。
    shape: Shape = CircleShape,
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
    darkEdgeWidth: Dp = 1.2.dp,
    /**
     * r460 / iOS 27 N11「小玻璃随底下内容翻明暗」：开启后首绘采样 layer 平均亮度，
     * **翻转 tint 的色相**（背后内容偏亮 → 深烟熏；偏暗 → 白玻璃）——玻璃在两种
     * 内容上都可见。alpha 仍由调用方 tint/强度滑块控制（N5 与 N11 共存映射）。
     * 采样只在首绘做一次（全层 toBitmap 缩 32×32 求 luma，成本一次性），滚动不跟踪。
     */
    adaptiveTint: Boolean = false,
    /**
     * r883：按压聚光 —— 手指按下时，玻璃在**触点位置**亮起一片径向高光，同时整体提亮一档。
     *
     * 为什么这是核心而不是装饰：iOS 的玻璃对触摸有物理响应（触点处折射率变化，读作聚光），
     * 没有它，玻璃做得再通透也只是一张贴图。本组件把这件事做进底层，
     * 调用方不需要各自接线 —— 5 处玻璃面一次性获得同一种按压语言。
     *
     * 实现用 `PointerEventPass.Initial` **观察**事件而不消费，所以 clickable / 滚动
     * / 手势全部照常工作。0f = 关闭（性能敏感处）。
     */
    pressGlowAlpha: Float = 0.14f,
    /** r883：按下时 tint 的提亮倍率（0.30 = 比常态亮三成）。克制档，贴近 iOS 手感。 */
    pressTintBoost: Float = 0.30f,
    /**
     * r886：**按压缩放**（0.03 = 按下时缩到 97%）。0f = 关闭。
     *
     * 为什么必须有：真机实测证明，白色玻璃压在浅色内容上时，提亮与聚光几乎看不出来
     * （像素最大差 16/255）——「白上加白」是物理限制。iOS 在这种场合靠**位移/缩放**
     * 传达按压，这是唯一在亮底上可靠的反馈通道。
     *
     * 用绘制期 `graphicsLayer` 变换，不改布局 ⇒ 不影响点击热区，也不打断
     * `sampleOffsetPx`（它读的是布局坐标）。
     */
    pressScale: Float = 0.03f,
    /**
     * r884：**边缘折射带宽**（dp），0 = 关闭。
     *
     * 这是 r697「色散专项」结案之后，折射的第一条**不碰 shader** 的路：
     * 在已有模糊节点的同一次 `drawWithContent` 里，把录制层再画一遍 ——
     * 这一遍只缩到 (w-2·inset)/w，并且用「外形状 − 内缩形状」的环带裁掉中间。
     * 于是环带里是「略微靠内」的内容，与外圈正常内容在边界处错开几 px，
     * 肉眼读作边缘被折弯、玻璃有厚度。
     *
     * 为什么不会重蹈 r697 的覆辙：全程只有**一个** graphicsLayer、**一个** renderEffect，
     * 两遍绘制都在同一个 blur 之下，不存在「shader 与 blur 互相抹平/双双失效」。
     *
     * 代价：每帧多一次 drawLayer（同一张已录好的层，只是缩放矩阵不同），
     * 不新增离屏合成。胶囊尺寸下可忽略；全宽顶栏需真机看帧率。
     *
     * ⚠️ r884 真机定稿：初版 6dp/4dp（位移:带宽 ≈ 0.67）在**深色 + 高对比文字背景**上
     * 重影明显（胶囊上沿的标题被读出两层）。改成 8dp/2.5dp（≈ 0.31）后是「更宽更缓的
     * 压缩」，读作折弯而不是双影。**位移与带宽的比值不要回到 0.5 以上。**
     */
    refractionBand: Dp = 8.dp,
    /**
     * r884：**边缘内移量**（dp）—— 环带内容相对正常内容向中心收多少。
     * 2–5dp 是「有厚度」区间；>6dp 会读成重影（见上条真机结论）。
     */
    refractionInset: Dp = 2.5.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val density = LocalDensity.current
    val layoutDirectionForShape = LocalLayoutDirection.current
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

    // r883 按压态：坐标相对本玻璃容器，直接可用作高光圆心。
    // 用「changes 里是否还有按下的指头」判定，而不是等 Release —— 手势被上层抢走时
    // 收不到 Release，只等它会让高光卡在亮着。
    var pressPos by remember { mutableStateOf(Offset.Unspecified) }
    var isPressed by remember { mutableStateOf(false) }
    val reduceMotionForPress = com.tabula.v3.ui.components.rememberReduceMotion()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (reduceMotionForPress) {
            snap()
        } else {
            // 按下快（90ms，手感即时）、松开慢（260ms，像光慢慢散开）
            tween(if (isPressed) 90 else 260)
        },
        label = "glass_press_glow"
    )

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

    Box(
        modifier = modifier
            // r886：按压时整体微缩。绘制期变换，不动布局（热区与采样偏移都不受影响）。
            // 放在最外层，让阴影/描边/内容一起缩 —— 读作「被按下去」，而不是某一层在动。
            .graphicsLayer {
                val scale = 1f - pressScale * pressProgress
                if (scale != 1f) {
                    scaleX = scale
                    scaleY = scale
                }
            }
            .onGloballyPositioned {
                origin = it.positionInRoot()
                selfCoords = it
            }
            // r883：Initial pass 只读不消费 —— 子元素的 clickable / 滚动 / 手势不受影响。
            .then(
                if (pressGlowAlpha > 0f) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull() ?: continue
                                if (change.pressed) pressPos = change.position
                                isPressed = event.changes.any { it.pressed }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {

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
                // r884 几何折射：环带路径 + 分轴缩放。
                // 分轴是为了让水平/垂直的内移量都等于 insetPx —— 用等比缩放时，
                // 宽胶囊（160×44dp）的水平内移会是垂直的 3 倍多，读作横向拖影。
                val bandPx = with(density) { refractionBand.toPx() }
                val insetPx = with(density) { refractionInset.toPx() }
                val ringPath = remember(wPx, hPx, bandPx, shape, layoutDirectionForShape) {
                    ringPathFor(shape, Size(wPx, hPx), bandPx, layoutDirectionForShape, density)
                }
                val zoomX = if (wPx > 0f) (1f - insetPx * 2f / wPx).coerceIn(0.5f, 1f) else 1f
                val zoomY = if (hPx > 0f) (1f - insetPx * 2f / hPx).coerceIn(0.5f, 1f) else 1f
                val blurEffect = remember(blurPx) {
                    runCatching {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    }.getOrNull()
                }
                /**
                 * r487：模糊必须与 [drawLayer] 在**同一个 graphicsLayer 节点**上（单节点链，
                 * renderEffect 直接作用于 drawLayer 的输出）。
                 *
                 * ⚠️ r697 色散专项两轮实验结论（真机）：折射+色散**在 Android 上无法与 blur
                 * 共存**——①单节点 chain：RuntimeShader 的 content 总绑节点原始输入（无论链序），
                 * 折射/色散作用在未模糊内容上随后被 blur 抹平（r696 30dp 探针边缘零弯折）；
                 * ②两节点嵌套（外层 shader/内层 blur）：**blur 与 shader 双双失效**，玻璃退化
                 * 为透明片（r483 块以另一种形式复现）。结论：折射/色散在当前 Android
                 * RenderEffect 体系下不可实现，**色散正式放弃**（玻璃=模糊+染色+细边，
                 * r687 原状是唯一稳定的结构，模糊是核心功能不能为装饰冒险）。
                 */
                val composeEffect = remember(blurEffect, refractionEffect) {
                    val chained = when {
                        blurEffect == null -> refractionEffect
                        refractionEffect == null -> blurEffect
                        else -> RenderEffect.createChainEffect(blurEffect, refractionEffect)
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
                            // ── r884 边缘折射 ──
                            // 第二遍绘制：同一张层，压进环带、分轴缩小。
                            // 环带里看到的是「靠内几个 dp」的内容，与外圈正常内容在边界处错开，
                            // 肉眼读作玻璃边缘的折弯与厚度。两遍都在同一个 blur 之下。
                            val ring = ringPath
                            if (ring != null) {
                                clipPath(ring) {
                                    scale(
                                        scaleX = zoomX,
                                        scaleY = zoomY,
                                        pivot = this@drawWithContent.center
                                    ) {
                                        translate(-rel.x, -rel.y) {
                                            this@drawWithContent.drawLayer(layer!!)
                                        }
                                    }
                                }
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
        // r883：按下时整块玻璃提亮一档 —— 与触点聚光叠加，读作「被手指压出了光」。
        val pressedTint = if (pressProgress > 0.001f) {
            effectiveTint.copy(
                alpha = (effectiveTint.alpha * (1f + pressTintBoost * pressProgress)).coerceAtMost(1f)
            )
        } else {
            effectiveTint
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
                .background(pressedTint)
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

        // ── r883 按压聚光：跟随触点的径向高光 ──
        // 画在染色与描边**之上**、content 之下：光要盖在玻璃面上，但不能糊住文字。
        // 半径取 minDimension × 0.95 —— 胶囊高度 44dp 时约 42dp，比一个指肚大一圈，
        // 读作「一片被照亮」而不是一个亮点。
        if (pressProgress > 0.001f && pressPos != Offset.Unspecified) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .drawBehind {
                        val radius = size.minDimension * 0.95f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = pressGlowAlpha * pressProgress),
                                    Color.Transparent
                                ),
                                center = pressPos,
                                radius = radius
                            ),
                            radius = radius,
                            center = pressPos
                        )
                    }
            )
        }

        content()
    }
}

/**
 * r884：环形路径 = 外形状 − 内缩同形状（EvenOdd 填充自动成环）。
 *
 * 只支持 Rounded / Rectangle 两类 Outline —— 它们覆盖了本项目全部实际形状
 * （Pill=CircleShape 也走 Rounded）。Generic（任意 Path）返回 null，
 * 调用方据此跳过折射，**降级而不是崩**。
 *
 * 内缩量固定为 [bandPx]，所以环带在四边等宽，不受宽高比影响。
 */
private fun ringPathFor(
    shape: Shape,
    size: Size,
    bandPx: Float,
    layoutDirection: LayoutDirection,
    density: Density
): Path? {
    if (bandPx <= 0f) return null
    val innerWidth = size.width - bandPx * 2f
    val innerHeight = size.height - bandPx * 2f
    if (innerWidth <= 0f || innerHeight <= 0f) return null
    val outer = shape.createOutline(size, layoutDirection, density) as? Outline.Rounded ?: return null
    val inner = shape.createOutline(Size(innerWidth, innerHeight), layoutDirection, density) as? Outline.Rounded
        ?: return null
    return Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(outer.roundRect)
        // 内圈整体右移/下移 bandPx ⇒ 与外围同形状在四边等宽内缩。
        // 注意 translate 与 drawscope 包里的同名扩展靠 receiver 类型区分（此处 receiver 是 RoundRect）。
        addRoundRect(inner.roundRect.translate(Offset(bandPx, bandPx)))
    }
}
