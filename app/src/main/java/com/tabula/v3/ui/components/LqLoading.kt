package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor

/**
 * r957：**全 App 的加载态**，三种场景各一个入口。
 *
 * ## 改造前是什么样
 *
 * 7 处直接写 Material3 指示器，尺寸四档各不相同：
 *
 * | 场景 | 位置 | 改造前尺寸 |
 * |---|---|---|
 * | 页内转圈 | `DuplicateListScreen` | **28dp** |
 * | 页内转圈 | `PhotoSearchScreen` | **22dp** |
 * | 按钮内转圈 | `LqButton` | 16dp / 2dp 描边 |
 * | 按钮内转圈 | `AlbumCleanupScopePage` | 20dp / 2dp 描边 |
 * | 进度条 | `CleanupScopeSection` | 默认 4dp |
 * | 进度条 | `OcrIndexScreen` ×2 | **6dp + 自定义 track** |
 *
 * 同一类"正在加载"在四个页面长得不一样，改一次要改四处。
 *
 * ## 为什么分三个入口而不是一个
 *
 * 「页内居中转圈」「按钮内小转圈」「带进度的横条」是**三种不同语义**，硬塞进一个组件会让每个
 * 调用点都要传一堆"这次不用"的参数。所以分成三个函数，各自只有该场景需要的参数。
 *
 * **不合并的另一个理由**：按钮内转圈必须跟随按钮内容色（白字按钮上是白的），
 * 而页内转圈用强调色——颜色来源本来就不同。
 *
 * ## 档位约定
 *
 * - 页内转圈 **24dp**（22 与 28 的中间档，两处各让一点，视觉差异最小）；
 * - 按钮内转圈默认 **16dp**、描边 2dp（跟按钮字号同档）；大按钮可显式传 20dp；
 * - 进度条默认 **6dp** + 统一 track（原来 4dp / 6dp 两档，取多数派 6dp）。
 *
 * 要改全 App 的加载态，**改这里**，不要去调用点各改一次。
 */

/** 页内转圈的标准尺寸（22 / 28 曾并存，统一取中间档）。 */
val LqLoadingSize: Dp = 24.dp

/** 按钮内转圈的标准尺寸。 */
val LqButtonLoadingSize: Dp = 16.dp

/** 进度条标准高度（4 / 6 曾并存，取多数派）。 */
val LqProgressHeight: Dp = 6.dp

/**
 * 页内加载：居中转圈，用于列表 / 搜索结果 / 分析中的等待态。
 *
 * 调用点自己负责居中容器（`Box(contentAlignment = Center)`）与说明文字 ——
 * 不同页面的文案与间距不同，硬编码进组件反而要开一堆参数。
 */
@Composable
fun LqLoading(
    modifier: Modifier = Modifier,
    color: Color = LqColor.AccentBlue,
    size: Dp = LqLoadingSize
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = color
    )
}

/**
 * 按钮内加载：小转圈 + 2dp 描边，颜色**必须**跟随按钮内容色。
 *
 * 不做默认色是刻意的：按钮底可能是金黄、纯黑、白色，写死任何一个都会在某类按钮上看不清。
 */
@Composable
fun LqButtonLoading(
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = LqButtonLoadingSize
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = contentColor,
        strokeWidth = 2.dp
    )
}

/**
 * 进度条（0..1）：统一高度与 track，避免"同一条进度条在两个页面粗细不同"。
 *
 * [progress] 传 lambda 而不是 Float，是为了跟上 Material3 的新签名（读取发生在绘制阶段，
 * 进度每帧变化时不会重组整棵子树）。
 */
@Composable
fun LqLinearProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = LqColor.AccentBlue,
    /** null = 沿用 Material 默认轨道色（原来不传 track 的调用点保持原观感）。 */
    trackColor: Color? = null,
    height: Dp = LqProgressHeight
) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier.height(height),
        color = color,
        trackColor = trackColor ?: androidx.compose.material3.ProgressIndicatorDefaults.linearTrackColor
    )
}
