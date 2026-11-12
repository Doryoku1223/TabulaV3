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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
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
fun Modifier.glassCardSurface(isDark: Boolean, shape: Shape): Modifier = this
    .clip(shape)
    .background(
        if (isDark) lqCardColor(isDark) else Color.White.copy(alpha = 0.20f),
        shape
    )
    .border(
        width = 1.dp,
        color = Color.White.copy(alpha = if (isDark) 0.22f else 0.75f),
        shape = shape
    )
    .drawWithContent {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.06f else 0.10f),
                    Color.Transparent
                ),
                center = Offset(w * 0.22f, h * 0.06f),
                radius = maxOf(w, h) * 0.95f
            )
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.10f else 0.28f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = 2.dp.toPx()
            ),
            size = Size(w, 2.dp.toPx())
        )
        drawContent()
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
            // 填充：浅色 0.20（比 lqCardColor 的 0.16 略白，避免读成灰卡片）
            .background(
                if (isDark) lqCardColor(isDark) else Color.White.copy(alpha = 0.20f),
                shape
            )
            // 边：纯白均匀（渐变边在 1dp 描边上左右取中间值，会读成灰框）
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (isDark) 0.22f else 0.75f),
                shape = shape
            )
            .drawWithContent {
                val w = size.width
                val h = size.height

                // 层 1：常驻左上高光（画在内容之下，不压文字对比度）
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.06f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.22f, h * 0.06f),
                        radius = maxOf(w, h) * 0.95f
                    )
                )
                // 顶部亮线：光从上方来的暗示（玻璃厚度）
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.10f else 0.28f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 2.dp.toPx()
                    ),
                    size = Size(w, 2.dp.toPx())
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
