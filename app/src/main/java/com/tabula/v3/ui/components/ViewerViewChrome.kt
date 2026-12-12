// task: viewer-split
package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.tabula.v3.ui.util.HapticFeedback
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqViewerTone

/**
 * r870（P3-07）：查看器里的「图里的文字」浮层。
 *
 * 刻意用 `SelectionContainer`：这张图的文字最常见的用途是**复制其中的地址/号码/菜名**，
 * 只读文本会逼用户截图再手打。高度封顶 320dp，正文自己滚动，不把照片挤没。
 */
@Composable
internal fun OcrTextSheet(
    text: String,
    onDismiss: () -> Unit,
    /**
     * r948：滚动状态由外部持有 —— 查看器在浮层打开时会把「照片区域」的上下拖动转发到这份状态，
     * 否则手指按在照片上那一次滑动什么都不会发生（用户报「第一次下滑划不动」）。
     */
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState()
) {
    // task: viewer-bottom：与底部动作区同一条口径 —— 宽屏抬到「状态栏 + 8dp」，手机档仍 12dp。
    // 背景画在 padding 之前，抬升只挪内容、不撕开纸面。
    val sheetBottomPad = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
        LqResponsive.bottomDockBottomPadding()
    } else {
        12.dp
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // r940：浮层自己吃掉指针事件。此前这里**只画不消费**，而查看器的上滑删除/下滑归类
            // 注册在根部 `PointerEventPass.Initial`（SwipeableViewerOverlay 的 r181 注释）——
            // Initial 在祖先侧先跑，子节点 Main pass 的消费轮不到它，于是「在文字上滑动」
            // 会被累计成垂直处置，上滑过半阈值就把这张照片删了（用户报障）。
            // 消费放在 Column 根、且在 padding 之前（命中区含留白）；滚动/选中/「收起」都在更深
            // 的节点、同一轮 Main pass 先跑到，不受影响；受影响的是同层下方的照片页与根部的
            // 点按关闭（detectTapGestures 会因 consumed 放弃）。
            // r948：到顶后继续往下拖 96dp = 收起（与详情抽屉同一条下滑关闭语义）。
            // 走 **Initial pass 且不消费**：只观察、不抢，正文滚动照旧（Main pass 更深节点先跑）。
            .pointerInput(Unit) {
                // r950：96dp 太钝 —— 用户往下拖一小段什么都不会发生（卡片已到顶，滚不动），
                // 体感就是"划不动"。降到 32dp：任何有意的下拖都立刻收起。
                val closeThreshold = 32.dp.toPx()
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pulled = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (!event.changes.any { it.pressed }) break
                        pulled += event.changes.sumOf { it.positionChange().y.toDouble() }.toFloat()
                        if (scrollState.value == 0 && pulled > closeThreshold) {
                            onDismiss()
                            break
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            // r950：**整张卡片**都能拖 —— 正文之外还有标题行 + 12/16dp 内边距，
                            // 那一段（≈60dp）以前既不能滚也不能点，手指落在上面就是"划不动"。
                            // 正文的 `verticalScroll` 是更深节点、同一轮 Main pass 先跑并消费，
                            // 所以这里只在「没人消费」时补位移，不会翻倍。
                            if (!change.isConsumed) {
                                val dy = change.positionChange().y
                                if (dy != 0f) scrollState.dispatchRawDelta(-dy)
                            }
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            // r969：顶圆角与详情抽屉统一走 `LqRadius.Sheet`（24dp，弹层那一档）。
            // 这里曾是 `Group`（20dp）—— 分组卡那一档，借来做抽屉顶是串档。
            .background(LqViewerTone.Sheet, RoundedCornerShape(topStart = LqRadius.Sheet, topEnd = LqRadius.Sheet))
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = sheetBottomPad)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.svo_ocr_title),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                // 文案刻意不用「关闭」：顶栏那颗才是关闭查看器，这里只收起浮层
                // （VideoControlsPlacementTest 也钉着「全文件只有一处『关闭』」）。
                text = stringResource(R.string.svo_collapse),
                color = LqViewerTone.Link,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(LqRadius.Inset))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(
                text = text,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(scrollState)
            )
        }
    }
}

/**
 * r236：查看器底部与「信息胶囊」并排的一枚动作胶囊（深色 62% 底 + 15dp 图标）。
 *
 * 刻意不用动作槽那种 28dp 图标大按钮：底部这一栏浮在照片上，每多一行就多压掉照片下缘一截
 * （画面框只有容器高度的 90%）。要加动作就加宽、不加高。
 *
 * r257 改成只留图标：带文字时信息胶囊一长（文件名/摘要），这一行宽度不够，文字会被挤成两行，
 * 反而把照片下缘压掉一截 —— 图标不需要文案也能认，无障碍名走 contentDescription。
 */
@Composable
internal fun ViewerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    // r473b / iOS 27 ⑦ clear：传入录制层时走 clear 玻璃（blur 12dp + 黑 35% 暗化〔N10〕）；
    // null 维持深色 62% 实底。
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    val context = LocalContext.current
    val rowModifier = Modifier
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            HapticFeedback.lightTap(context)
            onClick()
        }
        .padding(horizontal = 14.dp, vertical = 9.dp)
    val pillContent: @Composable () -> Unit = {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LqColor.AccentBlue,
            modifier = Modifier.size(15.dp)
        )
    }
    if (backdropLayer != null) {
        // r473b / iOS 27 ⑦ clear：真 backdrop 玻璃（blur 12dp + 黑 35% 暗化〔N10〕）。
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            modifier = rowModifier,
            shape = GlassShape.Pill,
            blurRadius = 12.dp,
            tint = Color.Black.copy(alpha = 0.35f),
            // r883：同页码条 —— 查看器内不做按压聚光（触摸是切图/关闭，不是按控件）
            pressGlowAlpha = 0f,
            // r886：同上，不做按压缩放
            pressScale = 0f,
            // r884：同上，clear 语义不做折射
            refractionBand = 0.dp,
            borderColor = Color.Transparent,
            darkEdgeColor = Color.Transparent,
            darkEdgeWidth = 0.dp
        ) {
            pillContent()
        }
    } else {
        Row(
            modifier = rowModifier
                .clip(GlassShape.Pill)
                .background(LqViewerTone.Pill),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pillContent()
        }
    }
}

/**
 * 上滑 / 下滑处置的手势提示条（r179 / r202 的样式，r763 把开销挪出组合相位）。
 *
 * 以前这里在**组合期**读 `hintProgress`（`animateFloatAsState` 的值），拖动时每帧都会让整个
 * 查看器重组一遍 —— 连同 HorizontalPager 与远端页面。实测（模拟器 + mock NAS，NAS 独有
 * 大图连续下滑 5 次）：janky 42.86%、50 分位 40ms。提示条本身只有一行图标 + 常量文字，
 * 常驻组合的代价可忽略；透明度改在 `graphicsLayer` 的绘制相位读，动画就不再引发重组。
 */
@Composable
internal fun BoxScope.SwipeHintLayers(
    progress: () -> Float,
    isExiting: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    hints: ViewerSwipeHints
) {
    if (isExiting) return
    if (canUp) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                // r757：原来 24dp —— 页码条（statusBar 以下 ≈ 44dp）的下沿被压住一小截。
                .padding(top = ViewerSwipePolicy.HINT_TOP_PADDING_DP.dp)
                .graphicsLayer { alpha = (-progress()).coerceIn(0f, 1f) }
                .clip(RoundedCornerShape(LqRadius.Group))
                .background(hints.upTint.copy(alpha = 0.85f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                hints.upIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                hints.upText,
                color = Color.White,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium
            )
        }
    }
    if (canDown) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
                .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                .clip(RoundedCornerShape(LqRadius.Group))
                .background(hints.downTint.copy(alpha = 0.85f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                hints.downIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                hints.downText,
                color = Color.White,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * 视频查看器的顶栏：页码与「关闭」在**同一条 44dp 横条**里。
 *
 * r849（用户第二次报障「视频播放器里页码与关闭又变回错位；白底竖版视频看不清」）。
 * 根因是同一件事被写在两处：页码条（状态栏 + 12dp + 20dp 行高）和关闭按钮（页面内 44dp 槽位），
 * 靠"两个数值恰好相等"对齐 —— r763 只是把差值调成 0，之后再改任一边字号/内距就重新错开。
 * 现在两者进同一个 Box：页码居中、关闭右端，垂直中心都等于 22dp，结构上不可能错行。
 *
 * 白底视频（竖屏录屏很常见）上白字会糊掉：底部渐变加深到 55%，页码再压一层半透明黑胶囊，
 * 「关闭」同样带胶囊底。视频页进不了玻璃录制层（SurfaceView），只能用纯色遮罩。
 *
 * @param pageText 空串表示只有一张（不显示页码，但「关闭」保留）。
 */
@Composable
internal fun VideoViewerTopBar(
    pageText: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        if (pageText.isNotEmpty()) {
            Text(
                text = pageText,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        androidx.compose.material3.TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
        ) {
            Text(
                // task: i18n-tail-2
                text = stringResource(R.string.common_close),
                color = Color.White,
                fontSize = LqFont.Caption,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
