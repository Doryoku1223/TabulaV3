package com.tabula.v3.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r948（用户报「长按出文字卡后，第一次下滑划不动，第二次才行」）：
 *
 * 卡片只占屏幕下部、手指多半还停在照片上，而浮层打开期间照片区的处置手势是关的（r940 防误删）
 * ⇒ 那一次滑动没有任何消费者。修法在查看器侧（照片区加一层转发），这里钉浮层自己这一半：
 *  - **第一次上滑就能滚**（不是第二次才生效）；
 *  - **到顶继续往下拖就收起**（与详情抽屉同一条下滑关闭，不必去点「收起」）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class OcrSheetGestureTest {

    @get:Rule
    val compose = createComposeRule()

    private val longText = buildString {
        repeat(40) { append("第${it}行：一段很长的识别文字，用来把浮层撑到 320dp 上限，好让它必须滚动。\n") }
    }

    @Test
    fun `第一次上滑就滚动`() {
        val scroll = ScrollState(0)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    OcrTextSheet(text = longText, onDismiss = {}, scrollState = scroll)
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(longText).performTouchInput { swipeUp() }
        compose.waitForIdle()

        assertTrue("第一次上滑就该滚起来（实测 ${scroll.value}）", scroll.value > 0)
    }

    @Test
    fun `在顶部继续往下拖就收起，不用点收起`() {
        val scroll = ScrollState(0)
        var dismissed = false
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    OcrTextSheet(text = longText, onDismiss = { dismissed = true }, scrollState = scroll)
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(longText).performTouchInput { swipeDown() }
        compose.waitForIdle()

        assertTrue("到顶下滑 96dp 应当收起浮层", dismissed)
    }

    @Test
    fun `在标题行上滑也能滚动，不再有拖不动的死区`() {
        // 用户报「第一次下滑划不动」三次；卡片顶部（标题行 + 12/16dp 内边距）约 60dp，
        // 以前那里既不能滚也不能点 ⇒ 手指落在上面整块没反应。现在整张卡片都能拖。
        val scroll = ScrollState(0)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    OcrTextSheet(text = longText, onDismiss = {}, scrollState = scroll)
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Text in image").performTouchInput {
            down(center)
            moveBy(Offset(0f, -300f))
            up()
        }
        compose.waitForIdle()

        assertTrue("标题行上滑也应滚动正文（实测 ${scroll.value}）", scroll.value > 0)
    }

    @Test
    fun `在标题行往下拖就收起`() {
        val scroll = ScrollState(0)
        var dismissed = false
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    OcrTextSheet(text = longText, onDismiss = { dismissed = true }, scrollState = scroll)
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Text in image").performTouchInput {
            down(center)
            moveBy(Offset(0f, 200f))
            up()
        }
        compose.waitForIdle()

        assertTrue("在顶部下拖 200px（≈76dp）应超过 32dp 门槛并收起", dismissed)
    }
}
