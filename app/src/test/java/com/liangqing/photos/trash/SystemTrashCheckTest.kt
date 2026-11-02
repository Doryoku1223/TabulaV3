package com.liangqing.photos.trash

import com.liangqing.photos.trash.SystemTrashCheck.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「经系统最近删除」到底成没成 —— 这个判定是报障 ① 的核心。
 *
 * 要紧的是**别把"没查到证据"和"确实没生效"混成一句话**：
 * 前者是我们的查询失败（要修查询），后者是用户的照片没进系统回收站（要修链路）。
 * 两种情况在界面上都表现为"最近删除里什么都没有"，指错方向就白改一轮。
 */
class SystemTrashCheckTest {

    @Test
    fun `查到条目 = MediaStore 层面成功`() {
        val report = SystemTrashCheck.verdictOf(count = 7, error = null)

        assertEquals(Verdict.FOUND, report.verdict)
        assertEquals(7, report.trashedCount)
        assertTrue(report.summary().contains("MediaStore 层面成功"))
    }

    @Test
    fun `查到 0 条 = 真的没生效`() {
        val report = SystemTrashCheck.verdictOf(count = 0, error = null)

        assertEquals(Verdict.EMPTY, report.verdict)
        assertTrue(report.summary().contains("没有生效"))
    }

    @Test
    fun `查询异常 = 失败，不能报成 0 条`() {
        val report = SystemTrashCheck.verdictOf(count = null, error = "SecurityException: x")

        assertEquals(Verdict.FAILED, report.verdict)
        assertTrue(report.summary().contains("查询失败"))
    }

    @Test
    fun `系统没返回计数也算失败`() {
        assertEquals(Verdict.FAILED, SystemTrashCheck.verdictOf(count = null, error = null).verdict)
    }

    @Test
    fun `失败与没生效的措辞必须不同`() {
        val empty = SystemTrashCheck.verdictOf(count = 0, error = null).summary()
        val failed = SystemTrashCheck.verdictOf(count = null, error = "boom").summary()

        assertNotEquals(empty, failed)
    }

    @Test
    fun `没跑过时明确写尚未自检`() {
        assertTrue(SystemTrashCheck.Report(Verdict.NOT_RUN).summary().contains("尚未自检"))
    }

    @Test
    fun `行内结论分开报照片与视频数，才能和厂商相册对上账`() {
        // 真机实测：MediaStore 10 项、小米相册「最近删除」9 张 —— 差的那一项很可能就是视频。
        val report = SystemTrashCheck.Report(Verdict.FOUND, trashedCount = 10, imageCount = 9, videoCount = 1)

        assertEquals("系统最近删除 10 项（照片 9 · 视频 1）", report.headline())
    }

    @Test
    fun `展开清单列出条目名并说明总数`() {
        val report = SystemTrashCheck.Report(
            Verdict.FOUND, trashedCount = 12, imageCount = 11, videoCount = 1,
            samples = listOf("a.jpg·照片", "b.mp4·视频")
        )

        val summary = report.summary()
        assertTrue(summary.contains("a.jpg·照片"))
        assertTrue(summary.contains("共 12 项"))
    }

    // ---------- 去向实验记录：报障"按钮与实际去向相反"就靠它定性 ----------

    @Test
    fun `数量变多说明确实进了系统最近删除`() {
        val attempt = SystemTrashCheck.TrashAttempt("移入系统最近删除", 2, before = 10, after = 12, apiOk = true)

        assertTrue(attempt.summary().contains("确实进了系统最近删除"))
    }

    @Test
    fun `数量没变说明没进系统最近删除`() {
        val attempt = SystemTrashCheck.TrashAttempt("移入系统最近删除", 2, before = 10, after = 10, apiOk = true)

        assertTrue(attempt.summary().contains("没有进系统最近删除"))
    }

    @Test
    fun `查不到数量时不硬下结论`() {
        val attempt = SystemTrashCheck.TrashAttempt("直接删除", 1, before = null, after = null, apiOk = true)

        assertTrue(attempt.summary().contains("无法判断"))
    }

    @Test
    fun `接口失败要单独说清楚`() {
        val attempt = SystemTrashCheck.TrashAttempt("直接删除", 1, before = 3, after = 3, apiOk = false)

        assertTrue(attempt.summary().contains("接口调用失败"))
    }
}
