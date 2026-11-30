package com.tabula.v3.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * 下滑归类模式的状态（r935，P1-7「拖拽状态持有者」第二块）。
 *
 * 原来这 8 个字段跟拖拽字段一起铺在 `SwipeableCardStackContent` 里，进入 / 退回阈值 / 2D 选择 /
 * 两张复位路径分散在四处各写一半，`onClassifyModeChange`、`onSelectedIndexChange` 两个外部回调
 * 也是四个地方各发一次 —— 想知道「归类的选中项到底谁在什么时候改」得把这四段对起来看。
 *
 * 现在状态与两个回调同住一个类：进入、退回、两种复位、2D 选择各是一个入口，
 * 每个入口自己负责「改哪几个字段 + 要不要通知外部」，调用方只管震动。
 *
 * **行为零变化**：字段与原声明一一对应（`isActive` 即原 `isClassifyMode`、`selectedIndex` 即原
 * `selectedAlbumIndex` …），默认值、复位成什么、`lastCalculatedIndex` / `lastIndexUpdateTime` 的
 * 节流与缓存判定、`lastSelectedIndex` 的「同一格只震一次」判定都逐项照搬；回调仍在原来那个时刻
 * 触发（原代码用的是 `launch(UNDISPATCHED)`，其实就是同步调用）。
 */
@Stable
internal class DeckClassifyState(
    private val onModeChange: ((Boolean) -> Unit)?,
    private val onIndexChange: ((Int) -> Unit)?,
) {
    /** 是否已进入归类模式（下滑越过第一阈值）。 */
    var isActive by mutableStateOf(false)
        private set

    /** 当前选中的标签索引：0 是「新建图集」按钮，1+ 对应 `albums[index - 1]`。 */
    var selectedIndex by mutableIntStateOf(0)
        private set

    /** 进入归类模式时的 X / Y，2D 选择按它算相对位移。 */
    var startX by mutableFloatStateOf(0f)
        private set
    var startY by mutableFloatStateOf(0f)
        private set

    /** 上次选中的索引，用于「同一格只震一次」。 */
    var lastSelectedIndex by mutableIntStateOf(-1)
        private set

    /** 上次切换标签的时刻：位置新鲜度判定与 Genie 等待时长都用它。 */
    var lastSelectionChangeAt by mutableLongStateOf(0L)
        private set

    /** 缓存上次算出的索引与算它的时刻（节流约 60fps）。 */
    var lastCalculatedIndex by mutableIntStateOf(-1)
        private set
    var lastIndexUpdateTime by mutableLongStateOf(0L)
        private set

    /** 索引更新节流间隔（约60fps）。 */
    val indexUpdateThrottleMs = 16L

    /**
     * 进入归类模式：记下起点、默认选中第一个相册（索引 1，索引 0 是新建按钮），通知外部。
     */
    fun enter(startX: Float, startY: Float, hasAlbums: Boolean) {
        val defaultIndex = if (hasAlbums) 1 else 0
        isActive = true
        this.startX = startX
        this.startY = startY
        selectedIndex = defaultIndex
        lastSelectionChangeAt = SystemClock.uptimeMillis()
        lastSelectedIndex = defaultIndex
        onModeChange?.invoke(true)
    }

    /**
     * 手指退回第一阈值以内：退出归类模式，选中项清回 0。
     *
     * 与 [resetForNewCard] 的区别是这里不清缓存 / 节流时间（原代码就是这样，别顺手统一）。
     */
    fun exitBelowThreshold() {
        isActive = false
        selectedIndex = 0
        startY = 0f
        lastSelectionChangeAt = SystemClock.uptimeMillis()
        lastSelectedIndex = -1
        onModeChange?.invoke(false)
    }

    /** [com.tabula.v3.ui.components.SwipeableCardStackContent] 里 `resetDragState()` 的复位（清缓存与节流）。 */
    fun resetForNewCard(hasAlbums: Boolean) {
        isActive = false
        // 默认选中第一个相册（索引1，因为索引0是新建按钮）
        selectedIndex = if (hasAlbums) 1 else 0
        lastSelectionChangeAt = SystemClock.uptimeMillis()
        startX = 0f
        startY = 0f
        lastSelectedIndex = -1
        lastCalculatedIndex = -1  // 重置缓存的计算索引
        lastIndexUpdateTime = 0L  // 重置节流时间
        onModeChange?.invoke(false)
    }

    /** `executeGenieAnimation` 的 `finally` 收尾：只清这几个（原代码就没清缓存）。 */
    fun resetAfterAnimation() {
        isActive = false
        selectedIndex = 0
        lastSelectionChangeAt = SystemClock.uptimeMillis()
        startX = 0f
        lastSelectedIndex = -1
        onModeChange?.invoke(false)
    }

    /**
     * 2D 选择落地：候选索引 + 当前时刻。
     *
     * 节流（[indexUpdateThrottleMs]）、候选去重、和 [selectedIndex] 的比较都在这里，
     * 索引真的换了才写 [lastSelectionChangeAt] 并通知外部。
     *
     * @return 这一次要不要震：外部开关打开、换到了另一格、且不是刚进入的缘故。
     */
    fun offerSelection(
        candidate: Int,
        now: Long,
        justEntered: Boolean,
        allowVibrate: Boolean,
    ): Boolean {
        // 性能优化：节流，避免每帧都算索引
        if (!justEntered && now - lastIndexUpdateTime < indexUpdateThrottleMs) return false
        // 只有索引真正变化时才算「一次选择」
        if (candidate == lastCalculatedIndex && !justEntered) return false
        lastCalculatedIndex = candidate
        lastIndexUpdateTime = now

        if (candidate == selectedIndex && !justEntered) return false
        val shouldVibrate = allowVibrate && candidate != lastSelectedIndex && !justEntered
        selectedIndex = candidate
        lastSelectionChangeAt = now
        lastSelectedIndex = candidate
        onIndexChange?.invoke(candidate)
        return shouldVibrate
    }
}

/**
 * 两个回调用 [rememberUpdatedState] 包一层：持有者只建一次（拖动中重建会把归类状态清空），
 * 但每次重组都取到父级最新的 lambda。
 */
@Composable
internal fun rememberDeckClassifyState(
    onModeChange: ((Boolean) -> Unit)?,
    onIndexChange: ((Int) -> Unit)?,
): DeckClassifyState {
    val latestModeChange = rememberUpdatedState(onModeChange)
    val latestIndexChange = rememberUpdatedState(onIndexChange)
    return remember {
        DeckClassifyState(
            onModeChange = { latestModeChange.value?.invoke(it) },
            onIndexChange = { latestIndexChange.value?.invoke(it) },
        )
    }
}
