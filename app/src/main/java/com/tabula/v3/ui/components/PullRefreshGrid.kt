package com.tabula.v3.ui.components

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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefreshGrid(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier
    ) {
        content()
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
