package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * 2. **圈要转到真刷新结束** —— 传入的 action 必须自己等真实重载跑完。NAS 扫描要十几秒，
 *    提前收圈就是"看着刷完了其实还在转"；反过来本地重查几十毫秒就回来，一闪而过会被
 *    当成"没刷新"。所以 [rememberRefreshAction] 的最短时长只是**下限**，不是上限。
 *
 * 观感：**页面本身不下拉、不回弹**（用户 2026-11-03 参照小红书 / IT之家首页定的口径），
 * 只有顶部那枚指示器跟着下拉逐渐出现，并在刷新期间一直转着。
 * r148 / r149 做过「内容跟着拉力下滑再弹簧回弹」，两轮都被判不跟手，已整条撤掉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefreshGrid(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 指示器往下让开多少。图库主页的刷新框从屏幕顶起算、顶栏叠在它上面，
     * 不给这个偏移就会被标题栏压住 —— 用户下拉时看不到任何反馈。
     * 传各页**实际量到的顶栏高度**，别写常量；顶栏本来就在框外面的页面传 0。
     */
    indicatorTopInset: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()

    // **modifier 必须原样透传**：调用方常传 `Modifier.weight(1f)`（例如四清单页要把底部
    // 批量动作栏留在屏内）。这里若再叠一个 `fillMaxSize()`，weight 会被吃掉，
    // 动作栏就被挤出屏幕 —— 这正是"选中照片后底部操作栏不见了"的成因。
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        // 1.3.1 的 indicator 槽位不带参数，state / refreshing 从外层闭包拿。
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = refreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = indicatorTopInset)
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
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
