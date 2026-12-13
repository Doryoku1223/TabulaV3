package com.tabula.v3.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor

/**
 * r464：玻璃强度（iOS 27 N5 滑块 0..100）到各视觉通道的映射——从 ModeToggle 抽出，
 * 让「默认档 50 正好落在 r450 真机验收过的通透度」这一保证有单测钉死（r451 留白补齐）。
 *
 * 分段语义（iOS 27 N5）：0 = ultra clear，50 = 系统默认（= r450 验收过的通透度），
 * 100 = fully tinted。分段映射保证默认档两侧线性、默认档值不变。
 *
 * 全部纯函数；调用方（ModeToggle 等）只做 Compose 包装。
 */
/** 玻璃强度线性插值（t 已归一到 0..1）。 */
internal fun glassMix(start: Float, end: Float, t: Float): Float =
    start + (end - start) * t.coerceIn(0f, 1f)

/** 玻璃强度归一（0..100 → 0..1，越界 coerce）。 */
internal fun glassIntensityNormalized(raw: Int): Float = raw.coerceIn(0, 100) / 100f

/**
 * 真 backdrop 玻璃的染色 alpha。
 * 锚点（浅色）：0 → 0.03（ultra clear）、50 → 0.08（r450 默认档）、100 → 0.34（fully tinted）。
 * 深色整体 +0.02（深底下需要稍高的白度才可见）。
 */
internal fun glassTintAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    (if (intensity <= 0.5f) {
        glassMix(0.03f, 0.08f, intensity / 0.5f)
    } else {
        glassMix(0.08f, 0.34f, (intensity - 0.5f) / 0.5f)
    }) + if (isDarkTheme) 0.02f else 0f

/**
 * r451 / iOS 27 N4 暗化边缘 alpha。
 * r689（用户实锤「底部胶囊有明显边框」）：原 glassMix(0.10, 0.34) 在默认档 51 ≈ 黑 22%
 * × 1.8dp 宽——浅色主题白底上读作「画了一圈深灰框」（Apple 真机边缘是折射自然的
 * 1px 级过渡，没有画出来的框）。收窄减淡：端点 0.10→0.04、0.34→0.20，配合宽度
 * 1.8→1.2dp（ModeToggle 调用点）。深色档黑压黑底无感，不受影响。
 */
internal fun glassDarkEdgeAlpha(intensity: Float): Float = glassMix(0.04f, 0.20f, intensity)

/**
 * r451 / iOS 27 N4 specular 高光边 alpha（深浅不同基线）。
 *
 * ⚠️ r483 下调（浅 0.55..0.85 → 0.30..0.55；深 0.35..0.60 → 0.22..0.40）：
 * 真机放大取证发现胶囊内部几乎读不出背后内容 —— 原来的亮边 + 上缘柔光把所有
 * 白都叠在「脸」上，玻璃的通透被自己的高光糊掉。iOS 的 specular 是**细窄边缘**，
 * 不是整面白雾；高光该在 border 上，不该在面色里。
 */
internal fun glassBrightEdgeAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.22f, 0.40f, intensity) else glassMix(0.30f, 0.55f, intensity)

/**
 * 上缘柔光 alpha（N4 更亮高光的强度联动）。
 *
 * ⚠️ r483 大幅下调（浅 0.45..0.85 → 0.05..0.16；深 0.10..0.28 → 0.03..0.10）：
 * 原默认档 50 时浅色顶部是 **white 0.65** —— 相当于往整块玻璃脸上刷了 65% 白漆，
 * 这是「像白卡」的第二个机制原因（第一个是染色 >0.16，见 glassTintAlpha 注释）。
 * iOS 玻璃面上只有极淡的顶部提亮，厚度感交给折射与边缘。
 */
internal fun glassHighlightTopAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) glassMix(0.03f, 0.10f, intensity) else glassMix(0.05f, 0.16f, intensity)

/** N11 随内容翻明暗的自适应 tint：只翻转色相，alpha 沿用调用方（强度滑块 N5）。 */
internal fun glassAdaptiveTint(baseTint: Color, contentLuma: Float?): Color {
    if (contentLuma == null) return baseTint
    return when {
        contentLuma > 0.6f -> baseTint.copy(red = 0f, green = 0f, blue = 0f)
        contentLuma < 0.3f -> baseTint.copy(red = 1f, green = 1f, blue = 1f)
        else -> baseTint
    }
}

/**
 * r487：两枚底部胶囊共享的玻璃外观 token —— 首页「卡片/图库」[ModeToggle] 与
 * 各浏览页底部「筛选」[FilterDock] 都从这里取值。
 *
 * 以前两处各写一套：ModeToggle 走强度映射、有上缘柔光和半透明拇指；FilterDock 把
 * tint 0.08/0.10、border 0.70、darkEdge 0.22、blur 14dp 全写死且不读滑块 ⇒
 * 同一 App 两枚胶囊在深浅主题、强度滑块下必然漂移（用户 r487 实锤「风格没统一」）。
 * 现在统一由本函数供值，护栏 GlassDockConsistencyTest 静态钉死两处都调用它。
 */
internal data class GlassDockTokens(
    val blurRadiusDp: Float,
    val tintAlpha: Float,
    val darkEdgeAlpha: Float,
    val brightEdgeAlpha: Float,
    val highlightTopAlpha: Float,
    val legibilityAlpha: Float
)

internal fun glassDockTokens(intensity: Float, isDarkTheme: Boolean): GlassDockTokens =
    GlassDockTokens(
        blurRadiusDp = glassBlurRadiusDp(intensity),
        tintAlpha = glassTintAlpha(intensity, isDarkTheme),
        darkEdgeAlpha = glassDarkEdgeAlpha(intensity),
        brightEdgeAlpha = glassBrightEdgeAlpha(intensity, isDarkTheme),
        highlightTopAlpha = glassHighlightTopAlpha(intensity, isDarkTheme),
        legibilityAlpha = glassLegibilityAlpha(intensity, isDarkTheme)
    )

/**
 * r766 收口：真玻璃「上缘柔光」画刷（N4 brighter specular 顶部提亮）。
 *
 * 原来在 ModeToggle / FilterDock / FixedTagBar / AlbumDropTarget / DeckGalleryGrid 五处
 * 逐字重复同一段 `Brush.verticalGradient(listOf(White·highlightTopAlpha, White·(深 0.02 / 浅 0.08)))`
 * —— 以前调上缘亮度要改五份、漏一份就漂（与 r487「风格没统一」同因）。收成唯一实现。
 * 零观感变化：像素与逐字复制版完全一致。
 */
internal fun glassHighlightBrush(tokens: GlassDockTokens, isDarkTheme: Boolean): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = tokens.highlightTopAlpha),
            Color.White.copy(alpha = if (isDarkTheme) 0.02f else 0.08f)
        )
    )

/**
 * r768 收口：真玻璃兜底分支用的「描边画刷」令牌版（上亮下淡）。
 *
 * ModeToggle / FilterDock 原来各写一遍 `verticalGradient(White·brightEdgeAlpha, White·brightEdgeAlpha*0.35)`。
 * 与 [glassHighlightBrush] 同属「边缘画刷家族」，收成唯一实现。零观感变化。
 */
internal fun glassBorderBrush(tokens: GlassDockTokens): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = tokens.brightEdgeAlpha),
            Color.White.copy(alpha = tokens.brightEdgeAlpha * 0.35f)
        )
    )

/**
 * r768 收口：给定描边色 → 「上实下淡」的渐隐画刷。
 *
 * FixedTagBar / AlbumDropTarget 的 chip 兜底分支逐字重复 `verticalGradient(c, c.copy(alpha*0.5))`。零观感变化。
 */
internal fun glassBorderFade(color: Color): Brush =
    Brush.verticalGradient(
        colors = listOf(color, color.copy(alpha = color.alpha * 0.5f))
    )

/**
 * r487 / N5：模糊半径随强度走 14→18dp。**超清端仍是 r483 验收过的 14dp**，
 * 只有完全着色端才到 18dp（3 倍屏 54px）；26dp（78px）已被 r483 真机否决，不得回退。
 */
internal fun glassBlurRadiusDp(intensity: Float): Float = glassMix(14f, 18f, intensity)

/**
 * r487 / N7：可读性磨砂底 alpha。玻璃压在高对比照片上时，仅靠 0.08 染色挡不住背后的
 * 文字轮廓 ⇒ 胶囊文字与内容「打架」。这层底垫在模糊内容之上、玻璃染色之下，
 * 深色用烟熏深色而非白雾（白雾在深底上会发灰且压不住）。
 *
 * ⚠️ r881 方向修正（用户拍板「先做通透度」）：r487 那一轮把浅色一路顶到 0.67，
 * 是为了独自承担「文字不被背后内容盖住」。代价是**玻璃只透出约三分之一背景**，
 * 观感从「液态玻璃」退化成「不透明的白药丸」——这正是 r880 之前用户反复说
 * 「不像 iOS」的机制性原因。iOS 的分工不是这样：玻璃负责通透，可读性由
 * **文字本身的 vibrancy**（字重 + 极性阴影，见 [rememberGlassTextShadow]）承担。
 * 所以浅色改为 0.28..0.52（默认档 0.40，透出约六成背景），深色保持不动——
 * 深色磨砂底是 #1C1C1E 深灰黑，本来就在吸光，降它换不来通透、只会把
 * r514 实拍到的「背后白字截图与控件文字叠读」放回来。
 */
internal fun glassLegibilityAlpha(intensity: Float, isDarkTheme: Boolean): Float =
    if (isDarkTheme) {
        // r515 / D11（用户拍板，r881 复核保留）：深色清单页背后是高对比白字截图，
        // 0.44..0.74 挡不住（r514 真机实拍叠读）。0.60..0.90 ⇒ 默认档约 0.75。
        glassMix(0.60f, 0.90f, intensity)
    } else {
        // r881：0.52..0.82 → 0.28..0.52（默认 0.67 → 0.40），透出背景由三成提到六成。
        // r886：再收到 0.34..0.58（默认 0.46）。真机在**大字号文件名列表**上实拍发现 0.40
        // 挡不住背后的正文级大字（文件名糊完仍可辨形，与胶囊内文字打架）——文档小字可以，
        // 大字号不行。0.46 仍透出约 54%（原来 33%），但字不再「穿透」。
        glassMix(0.34f, 0.58f, intensity)
    }

internal fun glassLegibilityColor(intensity: Float, isDarkTheme: Boolean): Color =
    (if (isDarkTheme) LqColor.card(true) else Color.White)
        .copy(alpha = glassLegibilityAlpha(intensity, isDarkTheme))

/** 文字阴影的模糊半径（dp）。3dp ≈ 3x 屏 9px，细到只在字缘起一圈分离，不糊字。 */
private val glassTextShadowBlur = 3.dp

/**
 * r881：玻璃上文字的「极性阴影」—— 可读性从磨砂底转移到文字自身的最后一环。
 *
 * 为什么是**相反色**而不是统一黑影：
 * - 浅色玻璃上文字是深色（#1C1C1E / #6C6C70）。压在深色照片上时，黑影只会让字更黑、
 *   与背景一起糊掉；**白晕**才把深字从深背景里「托」出来。
 * - 深色玻璃上文字是白色，对称地需要黑晕。
 * 这就是 iOS vibrancy 的极性处理思路（浅底提亮、深底压暗），不是给所有字加一层黑投影。
 *
 * 前提：只用在**真玻璃面**里的文字。内容层卡片（[lqContentCardSurface]）不需要，
 * 那里是实色底、字与底本来就有 4.5:1 以上的对比。
 */
@Composable
internal fun rememberGlassTextShadow(isDarkTheme: Boolean): Shadow {
    val density = LocalDensity.current
    return remember(isDarkTheme, density) {
        val blurPx = with(density) { glassTextShadowBlur.toPx() }
        Shadow(
            color = if (isDarkTheme) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.70f),
            offset = Offset(0f, blurPx * 0.15f),
            blurRadius = blurPx
        )
    }
}
