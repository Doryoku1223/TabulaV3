package com.tabula.v3.ui.screens

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 回收站「彻底删除 / 清空」从三层压到两层（r301）后的统一文案。
 *
 * 去掉的是重复的那层，**信息一条都不能丢**：去向（系统「最近删除」/ 30 天）、
 * 清空的分相册明细、以及「要真正释放空间还得去系统里再删一次」这句。
 * 三处文案必须同源，否则下一次改文案又会漂成三种说法。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh-rCN") // 本测试断言中文措辞，锁中文环境
class TrashConfirmCopyTest {

    // task: i18n-tail-3：文案进资源后从这里解析，断言仍是同一条成句。
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun image(name: String, album: String?) = ImageFile(
        id = name.hashCode().toLong(),
        uri = Uri.parse("content://media/external/images/media/${name.hashCode()}"),
        displayName = name,
        dateModified = 1L,
        size = 1000L,
        width = 100,
        height = 100,
        bucketDisplayName = album,
        deletedAt = 1L
    )

    @Test
    fun `三处正文都带去向与释放空间提示`() {
        val bodies = listOf(
            TrashConfirmCopy.singleBody(context),
            TrashConfirmCopy.batchBody(context, 3),
            TrashConfirmCopy.clearBody(context, listOf(image("a", "Camera"), image("b", "Camera")))
        )

        bodies.forEach { body ->
            assertTrue(body, body.contains(context.getString(TrashConfirmCopy.destinationRes)))
            assertTrue(body, body.contains(context.getString(TrashConfirmCopy.freeSpaceRes)))
        }
    }

    @Test
    fun `单张正文说明只处理这一张`() {
        val body = TrashConfirmCopy.singleBody(context)

        assertTrue(body.startsWith("要允许两清把这张照片移入系统相册的「最近删除」吗？"))
    }

    @Test
    fun `批量标题与正文都带项数`() {
        assertEquals("移入系统最近删除（3 项）", TrashConfirmCopy.batchTitle(context, 3))
        assertTrue(TrashConfirmCopy.batchBody(context, 3).contains("这 3 项"))
        assertTrue(TrashConfirmCopy.batchBody(context, 1).contains("这 1 项"))
    }

    @Test
    fun `清空正文保留分相册明细且总数一致`() {
        val images = listOf(
            image("a", "Camera"), image("b", "Camera"), image("c", "Camera"),
            image("d", "Screenshots"),
            image("e", "WeiXin")
        )

        val body = TrashConfirmCopy.clearBody(context, images)

        assertTrue(body.startsWith("把回收站里这 5 项移入系统相册的「最近删除」？"))
        RecycleClearSummary.lines(context, images).forEach { line ->
            assertTrue("明细行 $line 应出现在正文里：$body", body.contains(line))
        }
        assertTrue(body.contains("Camera · 3 项"))
        assertTrue(body.contains("Screenshots · 1 项"))
        assertTrue(body.contains("WeiXin · 1 项"))
    }

    @Test
    fun `清空明细超过三行时折叠行也在正文里`() {
        val images = (1..6).map { image("p$it", "album-$it") }

        val body = TrashConfirmCopy.clearBody(context, images)

        assertTrue(body.contains("另有 4 个相册 · 4 项"))
        assertFalse(body.contains("album-6 · 1 项"))
    }

    @Test
    fun `空回收站不产生明细行`() {
        val body = TrashConfirmCopy.clearBody(context, emptyList())

        assertTrue(body.startsWith("把回收站里这 0 项"))
        assertFalse(body.contains("另有"))
    }
}
