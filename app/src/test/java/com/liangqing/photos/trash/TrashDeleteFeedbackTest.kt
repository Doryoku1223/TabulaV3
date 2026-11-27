package com.liangqing.photos.trash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r175：用户报「回收站删照片后屏幕下方那条黄色长条不实用，删掉」。
 *
 * 那条是删除成功后 LENGTH_LONG 的自检 Toast（「刚删 N 项…系统最近删除 X → Y…」），
 * 普通用户用不上，还长期占着底部。这里把反馈契约定死：
 * **成功一律静默**（条目从列表消失本身就是反馈），**失败必须说清楚**（否则会以为删掉了）。
 * 诊断数据仍写 SystemTrashCheck.lastAttempt，供「诊断信息」导出，不显示给用户。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh")
class TrashDeleteFeedbackTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `删除成功不弹任何提示`() {
        assertNull(TrashDeleteFeedback.toastMessageOrNull(context = app, success = true, pendingCount = 2))
    }

    @Test
    fun `批量多少项成功都静默`() {
        listOf(0, 1, 2, 15, 200).forEach { count ->
            assertNull(
                "成功删 $count 项不该弹提示",
                TrashDeleteFeedback.toastMessageOrNull(context = app, success = true, pendingCount = count)
            )
        }
    }

    @Test
    fun `删除失败要说清楚仍留在回收站`() {
        val message = TrashDeleteFeedback.toastMessageOrNull(context = app, success = false, pendingCount = 3)

        assertNotNull(message)
        assertTrue(message!!.contains("删除未完成"))
        assertTrue(message.contains("仍留在回收站"))
    }

    @Test
    fun `失败提示的项数跟着实际待删数走`() {
        val three = TrashDeleteFeedback.toastMessageOrNull(context = app, success = false, pendingCount = 3)
        val seven = TrashDeleteFeedback.toastMessageOrNull(context = app, success = false, pendingCount = 7)

        assertTrue(three!!.contains("3 项"))
        assertTrue(seven!!.contains("7 项"))
        // 别退化成一句写死的通用文案：数量是判断"删了多少"的唯一线索。
        assertTrue(three != seven)
    }

    @Test
    fun `失败原文案保持不变`() {
        assertEquals(
            "删除未完成，5 项仍留在回收站",
            TrashDeleteFeedback.toastMessageOrNull(context = app, success = false, pendingCount = 5)
        )
    }
}
