package com.tabula.v3.ui.components.liquidglass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build

/**
 * r483 / iOS 27「液态」的定义性特征：**边缘折射（lensing）**。
 *
 * ── 为什么之前不像液态玻璃 ───────────────────────────────────
 * r449~r482 的 `BackdropGlassSurface` 只有「高斯模糊 + 染色 + 两条 border」。
 * 那是 iPhone 7 时代的毛玻璃（frosted），不是 Liquid Glass：真实液态玻璃在
 * **靠近边缘的一圈**会把背后内容「推弯」——边缘像素采样的是略靠内的位置，
 * 于是贴边的图元被压缩/放大，肉眼读作「这块玻璃有厚度、能折光」。
 * 没有这一圈，边缘只剩一条描边，看起来就是贴在屏幕上的塑料片。
 *
 * ── 实现方式（与 IosLiquidGlass 的色散同一范式）────────────────
 * 两层嵌套 renderEffect：
 * ```
 * 外层 RuntimeShader(REFRACTION_AGSL)   ← 采样「内层已模糊的结果」，做 UV 位移
 *   内层 createBlurEffect               ← 采样「录制层」并模糊
 * ```
 * 之所以能这样串，是因为 Compose 的 `graphicsLayer{renderEffect}` 作用于
 * **该节点子树渲染出来的内容**——外层节点拿到的 content 就是内层（已模糊）的画面。
 *
 * ── 红线 ────────────────────────────────────────────────────
 * ① AGSL 只有 API 33+（`LiquidGlassCapability.canShader`），31/32 一律返回 null
 *    ⇒ 退回纯模糊，不能崩、不能黑块。
 * ② AGSL **编译期不报错，构造 [RuntimeShader] 时才抛**（r430 血的教训），
 *    所以全程 `runCatching`，失败就当没开折射。
 * ③ shader 必须**原样返回 content 的 alpha**（`content.eval(uv)`），
 *    绝不能像早期色散那样硬写 `alpha=1.0` —— 录制层裁切后边缘是透明的，
 *    写死 1.0 会在胶囊外溢出一圈实心方块。
 */
private const val REFRACTION_AGSL = """
uniform shader content;
uniform float2 size;
uniform float2 halfSize;
uniform float strength;
uniform float band;

half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 d = coord - c;
    // 归一化到 -1..1（1 = 贴边）。圆角矩形用椭圆近似，胶囊形状误差可忽略。
    float2 n = d / max(halfSize, float2(1.0));
    float r = length(n);
    // 只在最外圈 band 比例内生效：band=0.30 表示靠外 30% 开始渐变。
    float edge = smoothstep(1.0 - band, 1.0, r);
    float2 dir = r > 0.001 ? d / r : float2(0.0);
    // 向中心收：边缘处采样略靠内的内容 ⇒ 背后图元被「吸」向边缘，形成折光。
    float2 uv = coord - dir * (strength * edge);
    return content.eval(uv);
}
"""

/** 折射强度默认 7dp：3 倍屏约 21px，肉眼可见弯折但不至于像放大镜。 */
internal const val REFRACTION_STRENGTH_DP = 7f

/** 折射生效的边缘带宽（占半径比例）。0.30 = 靠外 30% 起渐变。 */
internal const val REFRACTION_BAND = 0.30f

/**
 * 构造「边缘折射」renderEffect。
 *
 * @param widthPx  玻璃自身宽度（px）
 * @param heightPx 玻璃自身高度（px）
 * @param strengthPx 边缘最大内移量（px）
 * @return null 表示不可用（API<33 / 参数非法 / shader 构造失败），调用方退回纯模糊。
 */
internal fun refractionRenderEffect(
    widthPx: Float,
    heightPx: Float,
    strengthPx: Float
): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (widthPx <= 0f || heightPx <= 0f || strengthPx <= 0f) return null
    return runCatching {
        val shader = RuntimeShader(REFRACTION_AGSL).apply {
            setFloatUniform("size", widthPx, heightPx)
            setFloatUniform("halfSize", widthPx / 2f, heightPx / 2f)
            setFloatUniform("strength", strengthPx)
            setFloatUniform("band", REFRACTION_BAND)
        }
        RenderEffect.createRuntimeShaderEffect(shader, "content")
    }.getOrNull()
}
