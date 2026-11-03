package com.tabula.v3.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
 * 这里让内容自己跟着走（[PullShift]）。
 *
 * **手感为什么不能叠第二层动画**：`distanceFraction` 本身就是 Material3 用 `Animatable`
 * 驱动的 —— 手指在拉时它逐帧跟着走，松手时它自己带曲线地回落到 0。
 * r148 在这里又套了一层 `animateFloatAsState` + 欠阻尼弹簧，于是：
 * ① 拖动时每帧目标都在变，弹簧永远在追 → 内容落在手指后面；
 * ② 那层弹簧阻尼 0.55，回到底还会冲过头约 8dp → 松手发软、晃两下才停。
 * 现在改成**逐帧照抄**（`snapTo`），松手曲线直接用 M3 自己的；
 * 只有"触发刷新"那一下例外 —— 见 [holdUntilZero]。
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
    val shift = remember { Animatable(0f) }

    /**
     * 刷新期间 Material3 会把进度**钉在 1**（好让指示器停在顶上），刷完才放它回落到 0。
     * 不记这一笔的话，"刷新结束"那一帧照抄进度会让瓦片从顶上瞬移到下方 72dp 再弹回来。
     * 所以：进刷新就扣住，等进度真的回到 0 再接手。
     */
    var holdUntilZero by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) { if (refreshing) holdUntilZero = true }

    LaunchedEffect(state, maxShiftPx, refreshing) {
        snapshotFlow { state.distanceFraction to refreshing }
            .collect { (fraction, isRefreshing) ->
                if (holdUntilZero && !isRefreshing && fraction <= 0f) holdUntilZero = false
                val target = when {
                    holdUntilZero -> 0f
                    else -> PullShift.offsetPx(fraction, maxShiftPx, isRefreshing)
                }
                if (target == 0f && shift.value > 0f && holdUntilZero) {
                    // 只有这一瞬间用弹簧收 —— 直接赋值会从"拉满"硬跳到 0，看着像抽了一下。
                    // 阻尼 0.9：几乎不过冲，收得住但不生硬。
                    shift.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))
                } else {
                    shift.snapTo(target)
                }
            }
    }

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
                .graphicsLayer { translationY = shift.value }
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
