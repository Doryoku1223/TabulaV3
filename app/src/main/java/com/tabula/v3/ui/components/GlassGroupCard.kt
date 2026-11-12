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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
 * 展示型玻璃卡片表面（r438）：给综合统计这类「不需要按压」的卡片复用同一套材质。
 *
 * 与 [GlassGroupCard] 同源：白 0.20 填充 + 纯白边 + 常驻左上高光 + 顶部亮线。
 * 用法：替换原来的 `.clip(shape).background(cardColor)` 一行即可，**不动布局与 padding**。
 */
@Composable
fun Modifier.glassCardSurface(isDark: Boolean, cornerRadius: Dp): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        // r441：填充 0.26 → 0.42。背景已接近 249，0.26 只能抬 1 阶 = 看不出卡片；
        // 0.42 在灰底（216~249）上能抬 6~16 阶，玻璃板才「立」得起来。
        .background(
            if (isDark) lqCardColor(isDark) else Color.White.copy(alpha = 0.42f),
            shape
        )
        // 边框 1dp/0.75 → 1.5dp/0.92，边界更明确
        .border(
            width = 1.5.dp,
            color = Color.White.copy(alpha = if (isDark) 0.30f else 0.92f),
            shape = shape
        )
        .drawWithContent {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.10f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.06f),
                    radius = maxOf(w, h) * 0.95f
                )
            )
            // 顶部亮线 0.28 → 0.45
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.18f else 0.45f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = 2.dp.toPx()
                ),
                size = Size(w, 2.dp.toPx())
            )
            // 内壁折射环（r438 新增）：边缘内侧 2dp 的亮环，模拟玻璃厚度。
            // 这是「像贴纸」和「像玻璃板」的分界线 —— 之前完全没有这一层。
            val inset = 1.5.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = if (isDark) 0.16f else 0.46f),
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2, h - inset * 2),
                cornerRadius = CornerRadius(
                    (cornerRadius.toPx() - inset).coerceAtLeast(0f)
                ),
                style = Stroke(width = 3.dp.toPx())
            )
            // 内侧暗环（与 GlassGroupCard 同款厚度层次）
            val inner = inset + 3.dp.toPx()
            drawRoundRect(
                color = Color(0xFF6E7488).copy(alpha = if (isDark) 0.10f else 0.12f),
                topLeft = Offset(inner, inner),
                size = Size(w - inner * 2, h - inner * 2),
                cornerRadius = CornerRadius(
                    (cornerRadius.toPx() - inner).coerceAtLeast(0f)
                ),
                style = Stroke(width = 1.dp.toPx())
            )
            drawContent()
        }
}

/**
 * 设置分组的玻璃底框（r437）。
 *
 * 形态参考「存储统计」页的卡片（大圆角 + 半透明底），补齐它缺的三样玻璃质感：
 * **亮白边 + 常驻左上高光 + 顶部亮线**，并加按压反馈。
 *
 * 动画参数取自上游 `Kyant0/AndroidLiquidGlass` 的 LiquidButton：
 * `spring(dampingRatio = 0.5, stiffness = 300)` + 鼓起 `1 + 0.008 * progress`。
 * 上游的「高光跟随手指」需要按压坐标，而 interactionSource 拿不到坐标，
 * 所以这里做**中心径向高光**（按下即亮、松开即淡出），效果接近且实现可靠。
 *
 * ⚠️ 纯 Canvas + graphicsLayer：不碰 AGSL / RenderEffect（ColorOS 会出黑块）。
 * ⚠️ 阴影已去掉（r437 像素采样实锤：那圈「灰框」是 1.5dp 黑阴影晕出来的）。
 */
@Composable
fun GlassGroupCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    // 展示型卡片（综合统计等）不需要按压反馈，传 false 即可复用同一套材质
    enablePress: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // spring(0.5, 300)：0.5 阻尼 → 有回弹，和上游 LiquidButton 一致
    val progress by animateFloatAsState(
        targetValue = if (enablePress && pressed) 1f else 0f,
        animationSpec = spring(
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
            .clip(shape)
            // 填充：r438 第二轮 0.20 → 0.26（用户四项全选「整体偏弱」，要更实）
            .background(
                if (isDark) lqCardColor(isDark) else Color.White.copy(alpha = 0.42f),
                shape
            )
            // 边：1dp/0.75 → 1.5dp/0.92，边界更明确
            .border(
                width = 1.5.dp,
                color = Color.White.copy(alpha = if (isDark) 0.30f else 0.92f),
                shape = shape
            )
            .drawWithContent {
                val w = size.width
                val h = size.height

                // 层 1：常驻左上高光（画在内容之下，不压文字对比度）
                // r438 第二轮：0.10 → 0.18，让「光从左上打过来」看得出来
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.10f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.22f, h * 0.06f),
                        radius = maxOf(w, h) * 0.95f
                    )
                )
                // 顶部亮线 0.28 → 0.45
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.45f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 2.dp.toPx()
                    ),
                    size = Size(w, 2.dp.toPx())
                )
                // 内壁折射环（r438 新增）：边缘内侧 2dp 亮环，模拟玻璃厚度
                val inset = 1.5.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = if (isDark) 0.16f else 0.46f),
                    topLeft = Offset(inset, inset),
                    size = Size(w - inset * 2, h - inset * 2),
                    cornerRadius = CornerRadius(
                        (cornerRadius.toPx() - inset).coerceAtLeast(0f)
                    ),
                    style = Stroke(width = 3.dp.toPx())
                )
                // 内侧暗环（r441「厚度薄」）：白环内侧再收一条 1dp 淡灰，
                // 形成「白边 → 灰线 → 卡面」的层次 = 光穿过玻璃厚度的折射暗示。
                // 只有大卡片加；顶栏 44dp 小方块上这条会读成灰边（r440 已关）。
                val inner = inset + 3.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF6E7488).copy(alpha = if (isDark) 0.10f else 0.12f),
                    topLeft = Offset(inner, inner),
                    size = Size(w - inner * 2, h - inner * 2),
                    cornerRadius = CornerRadius(
                        (cornerRadius.toPx() - inner).coerceAtLeast(0f)
                    ),
                    style = Stroke(width = 1.dp.toPx())
                )

                drawContent()

                // 层 2：按压高光（中心径向，叠加在内容之上）
                if (progress > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f * progress),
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
