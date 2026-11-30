package com.tabula.v3.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 牌堆顶卡的拖拽状态（r935，P1-7「拖拽状态持有者」这一刀）。
 *
 * 原来是 5 个 `Animatable` + 12 个 `remember` 铺在 `SwipeableCardStackContent` 的 1448 行里，
 * 手势回调、三个动画函数、`graphicsLayer` 各改一半 —— 改一条判据要翻三处。现在它们同住一个类，
 * 谁能写、复位成什么都在这里能看全。
 *
 * **行为零变化**：字段与原声明一一对应（`offsetX` 即原 `dragOffsetX` …），弹簧参数、
 * 复位时机、一次性标记的置位/清零位置都原样保留。这一刀只换持有者，不动「谁在什么时候写」，
 * 所以不涉及手势时序。
 */
@Stable
internal class DeckDragState {
    val offsetX = Animatable(0f)
    val offsetY = Animatable(0f)
    val rotation = Animatable(0f)
    val alpha = Animatable(1f)
    val scale = Animatable(1f)

    /** 手势方向锁：一次拖动只认一个方向（上/下/水平），归位时清空。 */
    var lockedDirection by mutableStateOf(SwipeDirection.NONE)
    var isDragging by mutableStateOf(false)
    /** 是否发生过有效拖动（累计超过 8px）；没超过就按点击处理。 */
    var hasDragged by mutableStateOf(false)
    var accumulatedDistance by mutableFloatStateOf(0f)
    /** 本次拖动的起始时刻，用于松手时算停留时长（快速甩卡 vs 慢慢拖）。 */
    var startTime by mutableLongStateOf(0L)

    /** 三个阈值各只震一次：越过时置 true，回到阈值内再清。 */
    var swipeThresholdHapticTriggered by mutableStateOf(false)
    var deleteThresholdHapticTriggered by mutableStateOf(false)
    var classifyThresholdHapticTriggered by mutableStateOf(false)

    /**
     * 松手 / 取消：弹簧归位并清掉一次性标记。
     *
     * 弹簧参数（MediumBouncy + StiffnessLow）是调过的手感，换掉等于改回弹观感，别顺手「优化」。
     */
    suspend fun animateToRest() = coroutineScope {
        val smoothSpring = spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,  // 0.75，微弹跳更有活力
            stiffness = Spring.StiffnessLow  // 200，更平滑的过渡
        )
        launch { offsetX.animateTo(0f, smoothSpring) }
        launch { offsetY.animateTo(0f, smoothSpring) }
        launch { rotation.animateTo(0f, smoothSpring) }
        launch { alpha.animateTo(1f, smoothSpring) }
        launch { scale.animateTo(1f, smoothSpring) }

        lockedDirection = SwipeDirection.NONE
        swipeThresholdHapticTriggered = false
        deleteThresholdHapticTriggered = false
        classifyThresholdHapticTriggered = false
    }

    /** 瞬时归位：卡片此刻已被 Genie 吸走 / 已淡出，回弹没有意义。 */
    suspend fun snapToRest() {
        offsetX.snapTo(0f)
        offsetY.snapTo(0f)
        rotation.snapTo(0f)
        alpha.snapTo(1f)
        scale.snapTo(1f)
    }

    /** 动画收尾 = 瞬时归位 + 解锁方向（三个 `execute*Animation` 的 `finally` 里那条固定收尾）。 */
    suspend fun resetAfterAnimation() {
        snapToRest()
        lockedDirection = SwipeDirection.NONE
    }
}

@Composable
internal fun rememberDeckDragState(): DeckDragState = remember { DeckDragState() }
