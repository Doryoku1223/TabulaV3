package com.tabula.v3.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.components.rememberReduceMotion

/**
 * 设置分组内所有行共享的按压状态源（r437）。
 *
 * 为什么不用 `Modifier.pointerInput` 在卡片上直接监听：
 * r437 实测在 `Box` 上加 pointerInput **收不到任何事件**（连 `PointerEventPass.Initial`
 * 的最底层 `awaitPointerEventScope` 都是空的）——内层 `clickable` 的命中路径把父级挤掉了。
 * 改用 Compose 标准做法：把同一个 [MutableInteractionSource] 传给每一行的 clickable，
 * 由它上报 press / release，卡片再 `collectIsPressedAsState()` 读取。
 */
val LocalGroupPressSource = staticCompositionLocalOf<MutableInteractionSource?> { null }

/**
 * 内容层卡片的统一材质（r447 按 Apple HIG 收口）。
 *
 * ## 为什么不再用「玻璃」
 * r399 之后就一直在加高光 / 亮线 / 折射环，r439→r443 连调四轮仍被判定「白雾 / 脏灰 / 塑料倒角」。
 * r446 对照 Apple HIG 才定位到根因：**Liquid Glass 是控件层材质，规范明确「不要用在内容层」**，
 * 内容层应当使用**标准材质**。设置分组、统计卡片都属于内容层，所以越往「玻璃」上堆，越不像 iOS。
 *
 * ## 现在的做法（对应效果图 `docs/glass-3versions-2026-11-12.html` 的 C 版）
 * - 近实色填充：浅色白 **0.92**、深色 `lqCardColor`（#1C1C1E）——iOS 分组列表的底就是接近实色
 * - 圆角 **12dp**（iOS 分组列表口径；大卡片传 16dp）
 * - **去掉**：左上高光、顶部亮线、内壁折射环、白色亮边（那些是玻璃语言，用错层了）
 * - 保留：极淡描边（浅 3% 黑 / 深 6% 白），否则浅色下卡片与渐变底几乎同色、边界消失
 * - 保留按压动画（r437 起的 spring 鼓起）：用户明确要过「要有动画」，换材质不该把它一起砍掉
 *
 * ⚠️ 纯 Canvas / 无 AGSL：ColorOS 历史上对 RenderEffect 出黑块，这条红线不变。
 * ⚠️ 玻璃仍保留在**控件层**（顶栏图标 `ActionIconButton`、底部胶囊 `FilterDock` / `ModeToggle`），别把这里当借口一起改平。
 */
@Composable
fun Modifier.lqContentCardSurface(isDark: Boolean, cornerRadius: Dp = 12.dp): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(
            // r495（Q3 纸面层次）：浅深统一走 lqCardColor 实色纸面（原浅 0.92 近实色但仍有 8% 透）。
            lqCardColor(isDark),
            shape
        )
        .border(
            width = 1.dp,
            color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f),
            shape = shape
        )
}

/**
 * 展示型卡片表面（r438 建、r447 改为标准材质）：给综合统计这类「不需要按压」的卡片复用同一套材质。
 *
 * 用法：替换原来的 `.clip(shape).background(cardColor)` 一行即可，**不动布局与 padding**。
 */
@Composable
fun Modifier.glassCardSurface(isDark: Boolean, cornerRadius: Dp): Modifier =
    lqContentCardSurface(isDark, cornerRadius)

/**
 * 设置分组的底框（r437 建、r447 改为标准材质）。
 *
 * 历史：r437 加亮白边 + 左上高光 + 顶部亮线 + 内壁折射环；r439 加强、r441 通透、r442 回退、r443 提亮。
 * r446 对照 HIG 后确认这条路是错的——内容层不该是玻璃。现在只保留「近实色底 + 12dp 圆角 + 极淡描边」，
 * 让分组靠**留白与分隔线**分组（iOS 的做法），不再靠材质。
 *
 * 按压：保留 r437 的 spring(0.5, 300) 鼓起 `1 + 0.008 * progress`；中心径向高光保留
 * （它是**交互反馈**，不是静态材质，属规范允许的「瞬态交互强调」）。
 *
 * ⚠️ 阴影不要加回来：r437 像素采样实锤，那圈「灰框」就是 1.5dp 黑阴影晕出来的。
 */
@Composable
fun GlassGroupCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    // 展示型卡片（综合统计等）不需要按压反馈，传 false 即可复用同一套材质
    enablePress: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // spring(0.5, 300)：0.5 阻尼 → 有回弹
    val progress by animateFloatAsState(
        targetValue = if (enablePress && pressed) 1f else 0f,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = 0.5f,
            stiffness = 300f,
            visibilityThreshold = 0.001f
        ),
        label = "groupPress"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = 1f + 0.008f * progress
                scaleY = 1f + 0.008f * progress
            }
            .lqContentCardSurface(isDark, cornerRadius)
            .drawWithContent {
                val w = size.width
                val h = size.height
                drawContent()
                // 按下时的中心径向高光（交互反馈，松手即散）
                if (progress > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.10f * progress),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.42f),
                            radius = maxOf(w, h) * 0.75f
                        ),
                        blendMode = BlendMode.Plus
                    )
                }
            }
    ) {
        CompositionLocalProvider(LocalGroupPressSource provides interactionSource) {
            content()
        }
    }
}
