// task: androidtest
package com.tabula.v3.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.liangqing.photos.deck.DeckItem
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.SwipeStyle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 牌堆「下滑归类 vs 上滑删除」的方向互斥回归。
 *
 * 为什么这条比翻页更值得测：`CardStack.kt` 里上滑 = 删除（`onRemove`），下滑 = 归类
 * （`onClassifyModeChange` → `onClassifyToAlbum`），两者只靠方向锁定区分：
 * 锁成 UP 就进删除分支、锁成 DOWN 就进归类分支，斜向滑动还会落到 HORIZONTAL（翻页）。
 * **判错一次就是删错一张照片**，而这个判断埋在 40 行 if/else 里，只能靠真机手势回归。
 *
 * 覆盖四件事：
 * 1. 下滑 → 只归类，绝不删除；
 * 2. 上滑 → 只删除，绝不归类；
 * 3. 45° 斜滑 → 水平方向获胜（翻页），删除与归类都不触发；
 * 4. 短距离滑动 → 三个动作都不触发（防误触）。
 */
@RunWith(AndroidJUnit4::class)
class SwipeableCardStackDirectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var images: List<File>

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** 回调观测器：手势只管写这里，断言只看这里。 */
    private class Events {
        var index by mutableIntStateOf(0)

        val removed = mutableListOf<DeckItem>()
        val classified = mutableListOf<Pair<ImageFile, Album>>()
        val createdNew = mutableListOf<ImageFile>()

        /** 只记「进入归类模式」，退出时 `onClassifyModeChange(false)` 不算。 */
        var enteredClassifyMode = false
    }

    @Before
    fun prepareImages() {
        // 用真实可解码的小 JPEG：删除/归类的 Genie 动画要按 Uri 解一张缩略图，
        // 文件不存在时会走 fallback 分支，测到的就不是生产路径了。
        images = (0 until 3).map { i ->
            File(context.cacheDir, "androidtest_deck_$i.jpg").apply {
                if (!exists()) {
                    val bitmap = Bitmap.createBitmap(90, 120, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(android.graphics.Color.rgb(40 + i * 40, 80, 120))
                    outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    bitmap.recycle()
                }
            }
        }
    }

    private fun position(index: Int, total: Int): String =
        context.getString(R.string.deck_card_position, index, total)

    private fun deckOf(): ImmutableList<DeckItem> =
        images.mapIndexed { i, file ->
            DeckItem.Local(
                ImageFile(
                    id = i + 1L,
                    uri = Uri.fromFile(file),
                    displayName = "androidtest_deck_$i.jpg",
                    dateModified = 1_700_000_000_000L + i,
                    size = file.length(),
                    width = 90,
                    height = 120,
                    bucketDisplayName = "InstrumentationTest"
                )
            )
        }.toImmutableList()

    /** 挂载牌堆：一个图集（索引 1 是它），索引 0 留给「新建」。 */
    private fun mountDeck(events: Events) {
        val items = deckOf()
        val albums = listOf(Album(id = "album-1", name = "测试图集"))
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
                        currentIndex = events.index,
                        onIndexChange = { events.index = it },
                        onRemove = { events.removed += it },
                        genieController = remember { GenieAnimationController() },
                        swipeStyle = SwipeStyle.SHUFFLE,
                        enableSwipeHaptics = false,
                        albums = albums,
                        onClassifyToAlbum = { image, album -> events.classified += image to album },
                        onCreateNewAlbum = { events.createdNew += it },
                        onClassifyModeChange = { if (it) events.enteredClassifyMode = true }
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription(position(1, 3)).assertIsDisplayed()
    }

    /** 从顶牌中心执行一次拖动（坐标相对牌面，允许越出牌面边界）。 */
    private fun dragBy(dx: Float, dy: Float, durationMillis: Long) {
        composeRule.onNodeWithContentDescription(position(1, 3)).performTouchInput {
            swipe(
                start = center,
                end = center + Offset(dx, dy),
                durationMillis = durationMillis
            )
        }
    }

    @Test
    fun 下滑只归类不删除() {
        val events = Events()
        mountDeck(events)

        // 下滑 400px（阈值 ≈ 屏幕高 5%，约 120px），缓慢拖动避免速度触发其它分支
        dragBy(dx = 0f, dy = 400f, durationMillis = 500)

        composeRule.waitUntil(timeoutMillis = 10_000) {
            events.classified.isNotEmpty() || events.createdNew.isNotEmpty()
        }
        composeRule.waitForIdle()

        assertTrue("下滑应当进入归类模式", events.enteredClassifyMode)
        assertEquals("下滑归类时触发了「删除」", 0, events.removed.size)
        assertEquals("下滑不应该翻页", 0, events.index)
        assertEquals("应当归入选中的那个图集", 1, events.classified.size)
        assertEquals("album-1", events.classified.single().second.id)
    }

    @Test
    fun 上滑只删除不归类() {
        val events = Events()
        mountDeck(events)

        // 上滑 500px（删除阈值 ≈ 屏幕高 8%，约 190px）
        dragBy(dx = 0f, dy = -500f, durationMillis = 500)

        composeRule.waitUntil(timeoutMillis = 10_000) { events.removed.isNotEmpty() }
        composeRule.waitForIdle()

        assertEquals("上滑应当只删一张", 1, events.removed.size)
        assertFalse("上滑触发了归类模式", events.enteredClassifyMode)
        assertEquals("上滑不应该归类", 0, events.classified.size + events.createdNew.size)
        assertEquals("上滑不应该翻页", 0, events.index)
    }

    @Test
    fun 斜向滑动只有一个方向获胜() {
        val events = Events()
        mountDeck(events)

        // 严格 45°：按 CardStack 的锁定规则（纵向要 dy > dx*1.73 才算纵向），
        // 这一角度落进水平分支 ⇒ 只翻页。慢速拖动（≈590px/s < 800 速度阈值），
        // 让判定只依赖位移，避免不同设备触控采样率造成速度抖动。
        // 方向取「左下」：dx>0 是「上一张」，第 1 张时会被边界静默吞掉，测不出水平分支。
        dragBy(dx = -420f, dy = 420f, durationMillis = 1_000)

        composeRule.waitUntil(timeoutMillis = 10_000) { events.index == 1 }
        composeRule.waitForIdle()

        assertEquals("斜向滑动不该删除", 0, events.removed.size)
        assertFalse("斜向滑动不该进入归类模式", events.enteredClassifyMode)
        assertEquals("斜向滑动不该归类", 0, events.classified.size + events.createdNew.size)
        composeRule.onNodeWithContentDescription(position(2, 3)).assertIsDisplayed()
    }

    @Test
    fun 短距离滑动不触发任何动作() {
        val events = Events()
        mountDeck(events)

        // 30px + 慢速：既不到水平阈值（屏宽 25%），也远低于速度阈值
        dragBy(dx = 30f, dy = 0f, durationMillis = 600)
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.waitForIdle()

        // 再来一次短距离竖向（80px < 归类 5% 阈值）—— 误触删除最可能出现在这里
        dragBy(dx = 0f, dy = 80f, durationMillis = 600)
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.waitForIdle()

        assertEquals("短距离滑动不该翻页", 0, events.index)
        assertEquals("短距离滑动不该删除", 0, events.removed.size)
        assertFalse("短距离滑动不该进入归类模式", events.enteredClassifyMode)
        assertEquals("短距离滑动不该归类", 0, events.classified.size + events.createdNew.size)
        composeRule.onNodeWithContentDescription(position(1, 3)).assertIsDisplayed()
    }
}
