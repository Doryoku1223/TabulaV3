package com.tabula.v3.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * 图库各处共用的「下拉刷新」外壳。
 *
 * 为什么要抽出来：图集内容页、系统相册页、四份清单页、隔离区都要能下拉刷新，
 * 各写一份 `PullToRefreshBox` 的话，「刷新中」的文案、最小停留时长、失败提示迟早会各漂各的。
 *
 * 两条硬约束：
 * 1. **真的重读数据** —— `onRefresh` 由调用方提供真实的重载（重查 MediaStore / 重扫 NAS），
 *    不是把同一个列表再渲染一遍。
 * 2. **刷新态要有最短停留** —— 本地重查常常几十毫秒就回来了，指示器一闪而过，
 *    用户会以为"下拉没反应"，于是反复下拉。
 *
 * 观感：Material3 的 `PullToRefreshBox` 只让指示器往下走，瓦片是钉死不动的 ——
 * 手指在往下拽、画面却只有一个小小的圈在动，很容易被当成"没拉动"。
 * 这里让内容自己跟着下拉位移、松手后弹簧回弹（[PullShift] + spring）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefreshGrid(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    /** 拉满时内容最多下滑多少。太小看不出跟手，太大整屏都在晃。 */
    maxPullShift: Dp = 72.dp,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()
    val maxShiftPx = with(LocalDensity.current) { maxPullShift.toPx() }

    // distanceFraction 是 Material3 自己的进度（0 = 没拉，1 = 到了触发阈值），
    // 已经带过阻尼插值，不是手指位移本身 —— 直接拿它当位移驱动，手感才和图库一致。
    val shift by animateFloatAsState(
        targetValue = PullShift.offsetPx(state.distanceFraction, maxShiftPx, refreshing),
        // 0.55 的阻尼约冲过 12%：拉满 72dp 时弹过约 8dp，一眼能看出是"弹"而不是"滑回去"。
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pullContentShift"
    )

    // **modifier 必须原样透传**：调用方常传 `Modifier.weight(1f)`（例如四清单页要把底部
    // 批量动作栏留在屏内）。这里若再叠一个 `fillMaxSize()`，weight 会被吃掉，
    // 动作栏就被挤出屏幕 —— 这正是"选中照片后底部操作栏不见了"的成因。
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier
    ) {
        // graphicsLayer 而不是 offset：位移只影响绘制、不触发重新布局，
        // 每帧都在变的数值不会让 LazyGrid 重排。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = shift }
        ) {
            content()
        }
    }
}

/**
 * 下拉位移映射。单独抽出来是因为它有个必须守住的边界：
 * **没在拉的时候位移必须正好是 0** —— 差一点点就是"图库页停在那儿永远歪一截"。
 */
internal object PullShift {
    /**
     * @param refreshing 刷新进行中时位移必须归 0：Material3 会在刷新期间把距离进度钉在 1
     *   （好让指示器停在顶上），照抄这个进度的话，瓦片会一直悬在下方 72dp 直到重查结束 ——
     *   重查 NAS 可能好几秒，用户看到的就是"画面卡住了"。回弹到底、转圈交给指示器才对。
     */
    fun offsetPx(fraction: Float, maxShiftPx: Float, refreshing: Boolean = false): Float {
        if (refreshing || maxShiftPx <= 0f) return 0f
        return fraction.coerceIn(0f, 1f) * maxShiftPx
    }
}

/**
 * 把「刷新」包成带最短停留时长的一次性动作。
 *
 * 用它而不是直接在 `onRefresh` 里调挂起函数，是为了让指示器至少转够 [minVisibleMillis]，
 * 避免"闪一下就没"被当成没生效。
 */
@Composable
fun rememberRefreshAction(
    minVisibleMillis: Long = 600,
    action: suspend () -> Unit
): Pair<Boolean, () -> Unit> {
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val trigger: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                val started = System.currentTimeMillis()
                runCatching { action() }
                val elapsed = System.currentTimeMillis() - started
                if (elapsed < minVisibleMillis) {
                    kotlinx.coroutines.delay(minVisibleMillis - elapsed)
                }
                refreshing = false
            }
        }
    }
    return refreshing to trigger
}
