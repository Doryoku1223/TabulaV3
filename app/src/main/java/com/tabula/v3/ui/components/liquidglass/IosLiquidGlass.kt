package com.tabula.v3.ui.components.liquidglass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iOS 26 Liquid Glass 复刻（r444）。
 *
 * ── 技术路线（为什么不是 BackdropBlur）────────────────────────
 * 四段叠加，全部走 Android 原生 GPU 管线，不依赖第三方库：
 *
 * 1. **实时背景**：`background` 插槽画的是**真实的背后内容**（照片/渐变/列表），
 *    不是预烘焙的静态图。背景变（滚动、动画、换图），玻璃里的模糊同步变。
 * 2. **真实模糊**：内层 `graphicsLayer { renderEffect = createBlurEffect(...) }`
 *    —— `RenderEffect` 模糊的是**该节点的实际渲染结果**（API 31+，GPU 完成）。
 * 3. **色散**：外层 `graphicsLayer { renderEffect = createRuntimeShaderEffect(AGSL, "content") }`
 *    —— shader 的 `content` 就是「已模糊的背景」，对它做 R/B 通道 ±offset 采样。
 *    **offset 乘边缘权重**：中心 0、靠边才升到 1 ⇒ 只有边缘有极轻微红蓝分离，不是彩虹。
 * 4. **菲涅尔**：纯 Canvas。边缘径向亮环 + 左上主光斑 + 顶部亮线，低 alpha、随圆角裁剪。
 *
 * 嵌套两层 `graphicsLayer` 是关键：内层先把背景糊掉，外层再对「糊掉的结果」做色散。
 * 如果只用一层，色散会作用在原图上，边缘会出现硬彩边。
 *
 * ── 为什么不用 `Modifier.blur()` ─────────────────────────────
 * `Modifier.blur` 与 `createBlurEffect` 都只作用于**自身内容**。要「模糊背后」，
 * 必须让背景成为玻璃节点的内容 —— 所以 API 设计成 `background` 与 `content` 分离。
 *
 * ── 性能 ────────────────────────────────────────────────────
 * | 场景 | 开销 | 建议 |
 * |---|---|---|
 * | 单卡静态（320×160dp） | 一次离屏模糊 + 一次 3 采样 shader，中端机 < 1ms/帧 | 随便用 |
 * | 列表内 6+ 实例 | 每实例一次离屏合成，是主要卡顿源 | `dispersionPx = 0f` 关色散，或 `forceFallback = true` |
 * | 全屏玻璃 + 滚动 | 模糊半径每 +4dp，采样核面积约 ×1.4 | 模糊 ≤ 20dp |
 *
 * ── 兼容 / 降级 ─────────────────────────────────────────────
 * | 条件 | 行为 |
 * |---|---|
 * | API ≥ 33 | 模糊 + 色散 + 菲涅尔（完整） |
 * | API 31–32 | 模糊 + 菲涅尔（**无色散**） |
 * | API < 31 或 `forceFallback` | 柔和磨砂（半透明 + 菲涅尔，**无真实背景采样**） |
 * | ColorOS / HyperOS | **建议 `forceFallback = true`**（历史实测 AGSL 出黑块） |
 */

/** 玻璃参数，全部可从外部传入。 */
data class LiquidGlassSpec(
    /** 圆角。裁剪、菲涅尔环、色散边缘权重都跟它走。 */
    val cornerRadius: Dp = 24.dp,
    /** 模糊半径。8~20dp 是「玻璃」区间；>28dp 像磨砂塑料。 */
    val blurRadius: Dp = 14.dp,
    /** 基底染色透明度。要通透就必须小：0.04~0.08；>0.15 会盖住背景。 */
    val tintAlpha: Float = 0.06f,
    /** 基底染色。默认纯白；深色背景可给极淡冷色（0xFFEAF2FF）。 */
    val tintColor: Color = Color.White,
    /** 色散强度（px）。1~2px 克制；>4px 会像彩虹。设 0 省掉 shader。 */
    val dispersionPx: Float = 1.4f,
    /** 菲涅尔反光亮度。0.10~0.25；>0.35 刺眼。 */
    val highlightAlpha: Float = 0.18f,
    /** 强制降级为柔和磨砂（不采样背景）。 */
    val forceFallback: Boolean = false
)

/** 能力判定：模糊要 API 31，色散要 AGSL（API 33）。 */
object LiquidGlassCapability {
    val canBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val canShader: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

/**
 * 边缘色散 AGSL。`offset` 乘 `edge` 权重是「克制」的关键：
 * 不乘的话整块玻璃都在分离，会变成彩虹故障风。
 */
private const val DISPERSION_AGSL = """
uniform shader content;
uniform float2 size;
uniform float dispersion;

half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 d = coord - c;
    float len = length(d);
    float maxLen = length(c);
    float edge = smoothstep(maxLen * 0.55, maxLen, len);
    float2 dir = len > 0.001 ? d / len : float2(0.0);
    float2 offset = dir * dispersion * edge;

    half r = content.eval(coord + offset).r;
    half g = content.eval(coord).g;
    half b = content.eval(coord - offset).b;
    return half4(r, g, b, 1.0);
}
"""

/**
 * 液态玻璃容器：背景 + 玻璃 + 内容三层，**背景与玻璃必须同尺寸**。
 *
 * ```
 * IosLiquidGlass(
 *     background = { AsyncImage(model = photo, contentScale = Crop, modifier = Modifier.fillMaxSize()) },
 *     spec = LiquidGlassSpec(blurRadius = 18.dp, dispersionPx = 1.6f, highlightAlpha = 0.16f)
 * ) {
 *     Text("标题", Modifier.align(Alignment.Center), color = Color.White)
 * }
 * ```
 *
 * @param background 玻璃**背后**的真实内容。会被实时模糊，不是静态图。
 * @param spec 视觉参数。
 * @param content 玻璃上的内容（文字/图标），不参与模糊与色散。
 */
@Composable
fun IosLiquidGlass(
    background: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    spec: LiquidGlassSpec = LiquidGlassSpec(),
    content: @Composable BoxScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(spec.cornerRadius)
    val density = LocalDensity.current
    val blurPx = with(density) { spec.blurRadius.toPx() }
    val cornerPx = with(density) { spec.cornerRadius.toPx() }

    val useBlur = LiquidGlassCapability.canBlur && !spec.forceFallback
    val useShader = LiquidGlassCapability.canShader &&
        !spec.forceFallback && spec.dispersionPx > 0.01f

    Box(modifier = modifier.clip(shape)) {

        // ── 层 1+2：背景 → 模糊 → 色散 ────────────────────────
        // 外层负责色散（采样内层的模糊结果），内层负责模糊。
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (useShader) {
                        Modifier.graphicsLayer {
                            renderEffect = runCatching {
                                RenderEffect.createRuntimeShaderEffect(
                                    RuntimeShader(DISPERSION_AGSL).apply {
                                        setFloatUniform("size", size.width, size.height)
                                        setFloatUniform(
                                            "dispersion",
                                            spec.dispersionPx * density.density
                                        )
                                    },
                                    "content"
                                ).asComposeRenderEffect()
                            }.getOrNull()
                        }
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (useBlur) {
                            Modifier.graphicsLayer {
                                renderEffect = RenderEffect.createBlurEffect(
                                    blurPx, blurPx, Shader.TileMode.CLAMP
                                ).asComposeRenderEffect()
                            }
                        } else Modifier
                    )
            ) {
                background()
            }
        }

        // ── 层 3：基底染色 + 菲涅尔 ──────────────────────────
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    onDrawBehind {
                        // 降级时没有背景可透，用柔和半透明底代替（会「不透明」）
                        if (!useBlur) {
                            drawRect(Color.White.copy(alpha = 0.62f))
                        }
                        if (spec.tintAlpha > 0.001f) {
                            drawRect(spec.tintColor.copy(alpha = spec.tintAlpha))
                        }
                        drawFresnel(spec.highlightAlpha, cornerPx)
                    }
                }
        )

        // ── 层 4：内容 ───────────────────────────────────────
        Box(modifier = Modifier.matchParentSize(), content = content)
    }
}

/**
 * 菲涅尔反光：三层低 alpha 叠加。
 * - 边缘径向亮环：掠射角反光，越靠边越亮
 * - 左上主光斑：单一光源镜面高光
 * - 顶部亮线：光从上方掠过
 */
private fun DrawScope.drawFresnel(alpha: Float, cornerPx: Float) {
    if (alpha <= 0.001f) return
    val w = size.width
    val h = size.height
    val radius = CornerRadius(cornerPx)

    drawRoundRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.62f to Color.Transparent,
                0.92f to Color.White.copy(alpha = alpha * 0.55f),
                1f to Color.White.copy(alpha = alpha)
            ),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.72f
        ),
        cornerRadius = radius
    )

    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha * 0.85f),
                Color.Transparent
            ),
            center = Offset(w * 0.18f, h * 0.02f),
            radius = maxOf(w, h) * 0.7f
        ),
        cornerRadius = radius
    )

    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha * 1.3f),
                Color.Transparent
            ),
            startY = 0f,
            endY = 1.5.dp.toPx()
        ),
        size = Size(w, 1.5.dp.toPx()),
        cornerRadius = radius
    )
}
