package com.tabula.v3.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabula.v3.data.preferences.TopBarDisplayMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r662 用户报障：NAS 统一牌堆左上角日期显示成「58297 Sep」。
 *
 * 数据层根因（DATE_TAKEN 被 ×1000）由 `MediaStoreTakenMillisTest` 钉死；这里钉**显示层**：
 * `TopBar` 的 DATE 模式必须把毫秒时间戳打成「yyyy MMM」，并且只有真拿不到时间才退回索引。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class TopBarDateFormatTest {

    @get:Rule
    val compose = createComposeRule()

    private fun set(displayMode: TopBarDisplayMode, millis: Long?) = compose.setContent {
        MaterialTheme {
            TopBar(
                currentIndex = 0,
                totalCount = 62,
                onTrashClick = {},
                onSettingsClick = {},
                currentTimeMillis = millis,
                displayMode = displayMode
            )
        }
    }

    @Test
    fun `millisecond timestamp renders as year and month`() {
        set(TopBarDisplayMode.DATE, 1_793_473_680_000L)  // 2026-11-01（用户截图里的那张卡）
        compose.onNodeWithText("2026 Nov").assertIsDisplayed()
    }

    @Test
    fun `Date path would have shown the burned value when fed microseconds`() {
        // 旧代码把毫秒又 ×1000 才会出现「58xxx」；这里把「烧坏的值」直接喂进来，
        // 证明显示层只按毫秒解释 —— 数据层归一后自然正确，显示层不再需要第二道猜测。
        set(TopBarDisplayMode.DATE, 1_793_473_680_000_000L)
        compose.onNodeWithText("58802 Dec").assertIsDisplayed()
    }

    @Test
    fun `missing timestamp falls back to the index`() {
        set(TopBarDisplayMode.DATE, null)
        compose.onNodeWithText("1/62").assertIsDisplayed()
    }
}
