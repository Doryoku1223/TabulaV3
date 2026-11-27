// task: androidtest
package com.tabula.v3.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.liangqing.photos.deck.DeckItem
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.SwipeStyle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 牌堆方向语义的设备端（instrumentation）回归。
 *
 * 为什么这条最先做：`docs/HANDOFF.md` 记的语义是
 * **向左滑 = 下一张；向右滑 = 上一张；第一张时向右滑 = 静默回弹**，
 * 而这段判断埋在 `CardStack.kt` 的 dragEnd 分支里（`direction = if (dragOffsetX > 0) -1 else 1`，
 * 且 `direction < 0 && !hasPrev` 时只 `resetDragState()`），改任何一处手势/阈值代码都可能
 * 把它弄反或让边界崩掉 —— 以前只能靠人眼点。
 *
 * 断言不依赖视觉：顶牌的无障碍节点带 `deck_card_position`（"第 %1$d 张，共 %2$d 张"），
 * 既是「当前显示哪张」的观测点，也顺带守住 TalkBack 的位置朗读没被删。
 */
@RunWith(AndroidJUnit4::class)
class SwipeableCardStackSwipeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** 与 `CardStack.kt` 里 `deck_card_position` 的格式化方式保持一致。 */
    private fun position(index: Int, total: Int): String =
        context.getString(R.string.deck_card_position, index, total)

    private fun deckOf(count: Int): ImmutableList<DeckItem> =
        (0 until count).map { i ->
            DeckItem.Local(
                ImageFile(
                    id = i + 1L,
                    // uri 就是 ImageFile.key，必须互不相同，否则 key(item) 会让相邻卡复用状态。
                    uri = Uri.parse("file:///android_asset/does_not_exist_$i.jpg"),
                    displayName = "deck_test_$i.jpg",
                    dateModified = 1_700_000_000_000L + i,
                    size = 1024L,
                    width = 1200,
                    height = 1600,
                    bucketDisplayName = "InstrumentationTest"
                )
            )
        }.toImmutableList()

    @Test
    fun 左滑到下一张_右滑回上一张_第一张右滑静默回弹() {
        var index by mutableIntStateOf(0)
        val items = deckOf(3)

        composeRule.setContent {
            MaterialTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    SwipeableCardStack(
                        items = items,
                        currentIndex = index,
                        onIndexChange = { index = it },
                        onRemove = {},
                        genieController = remember { GenieAnimationController() },
                        swipeStyle = SwipeStyle.SHUFFLE,
                        // 震动在无振动马达的设备/模拟器上是无意义的噪声，也会让断言受副作用影响。
                        enableSwipeHaptics = false
                    )
                }
            }
        }

        // ① 初始是第 1 张
        composeRule.onNodeWithContentDescription(position(1, 3)).assertIsDisplayed()
        assertEquals(0, index)

        // ② 向左滑 = 下一张
        composeRule.onNodeWithContentDescription(position(1, 3)).performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 5_000) { index == 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(position(2, 3)).assertIsDisplayed()

        // ③ 向右滑 = 上一张
        composeRule.onNodeWithContentDescription(position(2, 3)).performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) { index == 0 }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(position(1, 3)).assertIsDisplayed()

        // ④ 第 1 张再向右滑：没有上一张 ⇒ 静默回弹，索引不变、不崩
        composeRule.onNodeWithContentDescription(position(1, 3)).performTouchInput { swipeRight() }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        assertEquals(0, index)
        composeRule.onNodeWithContentDescription(position(1, 3)).assertIsDisplayed()
    }
}
