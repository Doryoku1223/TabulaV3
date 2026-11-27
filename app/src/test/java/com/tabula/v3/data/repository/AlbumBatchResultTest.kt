package com.tabula.v3.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r173：批量「复制/移动到图集」以前只打 Log、不返回任何结果，
 * 界面选完目标图集后既不知道成功几张也不知道失败几张，表现为「点了没反应」。
 *
 * 这里钉住文案的硬性质：**只报真实兑现的份数，绝不把请求数当成功数**。
 * task: i18n-final 文案已迁 strings.xml，断言仍按中文默认资源（qualifiers=zh）钉住同一句话。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "zh")
class AlbumBatchResultTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `全成功复制只报实际成功数`() {
        val result = AlbumBatchResult(requested = 3, succeeded = 3, failed = 0, skipped = 0)
        assertEquals("已复制 3 张到「Camera」", result.message(context, isCopy = true, targetName = "Camera"))
    }

    @Test
    fun `全成功移动用移动措辞`() {
        val result = AlbumBatchResult(requested = 2, succeeded = 2, failed = 0, skipped = 0)
        assertEquals("已移动 2 张到「DCIM」", result.message(context, isCopy = false, targetName = "DCIM"))
    }

    @Test
    fun `部分失败要把失败数说出来`() {
        val result = AlbumBatchResult(requested = 3, succeeded = 2, failed = 1, skipped = 0)
        assertEquals("已复制 2 张到「Camera」，1 张失败", result.message(context, isCopy = true, targetName = "Camera"))
    }

    @Test
    fun `请求数不能冒充成功数`() {
        val result = AlbumBatchResult(requested = 5, succeeded = 3, failed = 2, skipped = 0)
        val message = result.message(context, isCopy = true, targetName = "Camera")
        assertTrue(message.contains("3 张到"))
        assertFalse(message.contains("5 张到"))
        assertTrue(message.contains("2 张失败"))
    }

    @Test
    fun `一张都查不到时不谎报成功`() {
        val result = AlbumBatchResult(requested = 3, succeeded = 0, failed = 0, skipped = 3)
        assertEquals("找不到选中的照片，未移动", result.message(context, isCopy = false, targetName = "Camera"))
    }

    @Test
    fun `全部写入失败给出可自助的提示`() {
        val result = AlbumBatchResult(requested = 3, succeeded = 0, failed = 3, skipped = 0)
        assertEquals("移动失败，请检查系统相册权限后重试", result.message(context, isCopy = false, targetName = "Camera"))
    }

    @Test
    fun `空选不产生任何动作文案`() {
        val result = AlbumBatchResult(requested = 0, succeeded = 0, failed = 0, skipped = 0)
        assertEquals("没有选中照片", result.message(context, isCopy = true, targetName = "Camera"))
    }
}
