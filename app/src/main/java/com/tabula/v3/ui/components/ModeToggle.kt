package com.tabula.v3.ui.components

import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqSurfaceTone
import com.tabula.v3.ui.util.HapticFeedback

/**
 * 模式切换器组件
 *
 * 用于在照片浏览模式和图集管理模式之间切换的胶囊形切换按钮。
 * 采用 iOS 风格的分段控件设计。
 *
 * r449：支持真 backdrop 玻璃。传入 [backdropLayer]（背后内容的录制层）时，
 * 胶囊会**真实采样并模糊**背后的照片（iOS 液态玻璃的核心行为）；
 * 不传则退回原来的纯 Canvas 玻璃（`AdaptiveGlass`），兼容低端机/未接线场景。
 */
@Composable
fun ModeToggle(
    isAlbumMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** 背后内容的录制层；其子树里**不能**包含本组件（否则自引用）。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    /** 录制层左上角在 root 坐标系的位置。 */
    backdropOrigin: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    // r451：真玻璃必须受「液态玻璃主题」总开关控制。此前只判 layer/canBlur，
    // 关掉开关胶囊仍是真玻璃 ⇒ 开关在这一个控件上形同虚设。
    val glassEnabled = LocalLiquidGlassEnabled.current
    // r451 / iOS 27：0 = ultra clear，50 = 系统默认，100 = fully tinted。
    val intensity = glassIntensityNormalized(LocalLiquidGlassIntensity.current)
    val useRealBackdrop = backdropLayer != null &&
        com.tabula.v3.ui.components.liquidglass.LiquidGlassCapability.canBlur &&
        glassEnabled

    // r451 / iOS 27：分段映射保证**默认档（50）正好落在 r450 真机验收过的 0.08/0.10 通透度**，
    // 只叠加 N3 更强扩散 + N4 暗化边缘/更亮高光；滑块右端才逐步走向 fully tinted（0.34）。
    // r487：与底部「筛选」FilterDock 共用同一份玻璃 token，杜绝两枚胶囊参数漂移。
    val tokens = glassDockTokens(intensity, isDarkTheme)

    // 容器背景色：iOS 风格 - 高透明度，让背景内容透过来
    // r417：深色原 18% 白 + 高光/边框全透明 ⇒ 胶囊轮廓在深色底上消失（用户报「夜间不清楚」同族），
    // 对齐 FilterDock r417 深色语言：白雾底加实 + 白细边 + 淡高光 + 阴影加深。
    // r449：真 backdrop 模式下染色必须压到 0.08/0.10 —— 玻璃的通透来自「背后被模糊的照片」，
    // 染色一旦上到 0.2 以上就把它盖成白卡（这正是过去「像白卡」的机制原因，不是参数没调）。
    val containerTint = when {
        useRealBackdrop -> Color.White.copy(alpha = tokens.tintAlpha)
        isDarkTheme -> Color.White.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.72f)
    }

    // r451 / iOS 27 N4：brighter specular highlights。上缘亮度随强度滑块走，
    // 下缘保持极低，避免整块发白；深色档整体压低防止刺眼。
    val highlightBrush = glassHighlightBrush(tokens, isDarkTheme)

    // 边框（AdaptiveGlass 兜底分支用）：与真玻璃分支同一套亮高光边口径。
    val borderBrush = glassBorderBrush(tokens)

    // 滑块颜色：iOS 风格 - 深色滑块与透明容器形成对比
    // r483：原来浅色是 #F2F2F7 @ 0.9 —— 那是一枚**不透明白片**，压在玻璃上直接把
    // 玻璃读成「普通分段控件」。iOS 26/27 的选中「拇指」本身也是玻璃：半透明白 +
    // 细亮边，让背后的模糊内容仍能透出来。
    val selectedBgColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.62f)
    }
    
    val textColor = LqColor.primaryText(isDarkTheme)
    // r640（用户报障⑩同族）：浅色玻璃下未选中项原用 Gray（两主题同值）——白 0.72 玻璃底上
    // 对比度不足。浅色改 iOS secondary 灰（更深一档）。
    // r887：深色也从 Gray(#808080) 改成 72% 白 —— 真机上 Gray 压在深灰玻璃上偏暗，
    // 与选中项的白差得不够明显；iOS 深色模式的未选中项本来就是白的不同透明度。
    val unselectedTextColor = if (isDarkTheme) Color.White.copy(alpha = 0.72f) else LqSurfaceTone.MutedLabel

    // r881：浅色磨砂底 0.67 → 0.40 后，可读性由文字自身的极性阴影接手
    //（深色字配白晕）。深色主题同样给白字配黑晕，两侧对称。
    val glassTextShadow = rememberGlassTextShadow(isDarkTheme)

    // 字体排版
    val fontSize = LqFont.Body

    // r938（r929 发现：系统字号 1.5 档时底部「卡片/图库」的 Albums 折成两行，选中胶囊压在字上）：
    // 每格宽度原来写死 80.dp，而 15sp×1.5 的 "Albums" 单行实测 ~82dp ⇒ 在 80dp 格里折成
    // 「Album / s」两行；拇指（选中胶囊）宽度也是同一个死值 80dp，折出来的第二行就露在胶囊外。
    // 现在格宽 = max(80dp, 实测单行最宽标签 + 16dp)：
    // - 常规字号实测 ≈50dp ⇒ 仍取 80dp，1.0 档像素零变化；
    // - 字号放大时格子跟着字长，标签不再折行，且拇指宽度/位移都用同一个 segmentWidth ⇒ 天然对齐。
    val labelStyle = androidx.compose.material3.LocalTextStyle.current.copy(
        fontSize = fontSize,
        // 选中档是 SemiBold（两档里最粗），按它量才够宽
        fontWeight = FontWeight.SemiBold,
        shadow = glassTextShadow
    )
    val cardLabel = stringResource(R.string.mt_card)
    val albumLabel = stringResource(R.string.mt_album)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 密度/fontScale 必须进 key：sp→px 随字体缩放变，只按文字缓存会拿到旧字号下的旧宽度。
    val segmentWidth = remember(cardLabel, albumLabel, labelStyle, measurer, density.density, density.fontScale) {
        val widestPx = listOf(cardLabel, albumLabel).maxOf { label ->
            measurer.measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false
            ).size.width
        }
        maxOf(80.dp, with(density) { widestPx.toDp() } + 16.dp)
    }

    // 滑块动画（格宽已按实测文字给足，拇指宽度/位移都用它）
    // r461 / iOS 27 N7③「减弱动态效果」：系统动画缩放全关（无障碍/开发者选项常见）
    // ⇒ 滑块弹性动画换成瞬时 snap，与 iOS「Reduce Motion 关闭弹性」同语义。
    val reduceMotion = com.tabula.v3.ui.components.rememberReduceMotion()
    val offsetX by animateDpAsState(
        targetValue = if (isAlbumMode) segmentWidth else 0.dp,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "toggle_offset"
    )

    // r883 拇指液滴：切换瞬间沿运动方向轻微拉伸再回弹（iOS 分段控件的细节）。
    // 独立的 Animatable，不改动上面已经验收过的 offsetX 动画 —— 零回归风险。
    // 首帧跳过，否则每次进页面拇指都会自己拉一下。
    val thumbStretch = remember { Animatable(1f) }
    var thumbStretchPrimed by remember { mutableStateOf(false) }
    LaunchedEffect(isAlbumMode) {
        if (!thumbStretchPrimed) {
            thumbStretchPrimed = true
            return@LaunchedEffect
        }
        if (reduceMotion) return@LaunchedEffect
        thumbStretch.snapTo(1f)
        thumbStretch.animateTo(1.045f, tween(durationMillis = 90))
        thumbStretch.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 420f))
    }

    // r417：深色阴影加深（原 0.05 扁平设计已弃）
    val shadowElevation = if (isDarkTheme) 6.dp else 12.dp
    val shadowAlpha = if (isDarkTheme) 0.30f else 0.15f
    
    val glassModifier = modifier.shadow(
        elevation = shadowElevation,
        shape = GlassShape.Pill,
        spotColor = Color.Black.copy(alpha = shadowAlpha),
        ambientColor = Color.Black.copy(alpha = shadowAlpha * 0.6f)
    )

    // 胶囊内容：两种玻璃实现共用同一份，避免走两条分支后外观漂移
    val body: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
        Box(
            modifier = Modifier.padding(4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
        // 滑动选中背景 - 深色模式下无阴影，保持扁平
        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(segmentWidth)
                // r883：液滴拉伸。在绘制阶段读 value，只重绘不重组。
                .graphicsLayer { scaleX = thumbStretch.value }
                .then(
                    if (isDarkTheme) Modifier else Modifier.shadow(
                        elevation = 2.dp,
                        shape = GlassShape.Pill,
                        spotColor = Color.Black.copy(alpha = 0.1f)
                    )
                )
                .clip(GlassShape.Pill)
                .background(selectedBgColor)
                // r483：拇指是半透明玻璃，靠一道细亮边把它从「同色背景」里分出来
                //（原来是实心白片，自带对比，不需要描边）。
                .border(
                    width = 0.6.dp,
                    color = Color.White.copy(alpha = if (isDarkTheme) 0.18f else 0.55f),
                    shape = GlassShape.Pill
                )
                .padding(vertical = 8.dp)
        ) {
             Text(text = " ", fontSize = fontSize) // Placeholder
        }

        // 按钮
        Row {
            // 卡片模式
            Box(
                modifier = Modifier
                    .width(segmentWidth)
                    .clip(GlassShape.Pill)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (isAlbumMode) {
                            HapticFeedback.lightTap(context)
                            onModeChange(false)
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    // task: ui-tail-i18n
                    text = cardLabel,
                    fontSize = fontSize,
                    fontWeight = if (!isAlbumMode) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (!isAlbumMode) textColor else unselectedTextColor,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = glassTextShadow),
                    // r929：兜底不再折行（格宽已按实测文字给足，正常档位下这行不生效）
                    maxLines = 1
                )
            }

            // 图库模式
            Box(
                modifier = Modifier
                    .width(segmentWidth)
                    .clip(GlassShape.Pill)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!isAlbumMode) {
                            HapticFeedback.lightTap(context)
                            onModeChange(true)
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = albumLabel,
                    fontSize = fontSize,
                    fontWeight = if (isAlbumMode) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isAlbumMode) textColor else unselectedTextColor,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = glassTextShadow),
                    // r929：兜底不再折行（格宽已按实测文字给足，正常档位下这行不生效）
                    maxLines = 1
                )
            }
        }
        }
    }

    if (useRealBackdrop) {
        // 真 backdrop：采样并模糊背后的照片（iOS 液态玻璃的核心行为）
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            layerOrigin = backdropOrigin,
            modifier = glassModifier,
            shape = GlassShape.Pill,
            blurRadius = tokens.blurRadiusDp.dp,  // r487：14→18dp 随强度；26dp 已被 r483 否决
            tint = containerTint,
            legibilityColor = glassLegibilityColor(intensity, isDarkTheme),
            highlightBrush = highlightBrush,
            borderColor = Color.White.copy(alpha = tokens.brightEdgeAlpha),
            borderWidth = 0.8.dp,
            darkEdgeColor = Color.Black.copy(alpha = tokens.darkEdgeAlpha),  // r451 N4 暗化边缘
            // r689（用户实锤「明显边框」）：1.8dp 太宽，浅色下读作画了一圈框——收窄 1.2dp，
            // alpha 已在 glassDarkEdgeAlpha 端点同步减淡（0.10/0.34 → 0.04/0.20）。
            darkEdgeWidth = 1.2.dp,
            // r460 / iOS 27 N11：小玻璃随底下内容翻明暗（首绘 luma 判定翻转 tint 色相，
            // alpha 仍走强度滑块）——牌堆照片墙明暗变化大，试点真机验证。
            adaptiveTint = true,
            content = body
        )
    } else {
        AdaptiveGlass(
            modifier = glassModifier,
            shape = GlassShape.Pill,
            blurRadius = if (isDarkTheme) 16.dp else 20.dp,  // 性能优化：降低模糊半径，减少GPU开销
            tint = containerTint,
            borderBrush = borderBrush,
            borderWidth = 1.dp,
            highlightBrush = highlightBrush,
            noiseAlpha = if (isDarkTheme) 0f else 0.06f,
            backdropConfig = BackdropLiquidGlassConfig.Bar.copy(cornerRadius = 100.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            body()
        }
    }
}

