package com.liangqing.photos.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r784（真机实测：备用机手机侧 11 张照片一张都没备份到 NAS，匹配率 0% ⇒ 熔断）。
 *
 * 原文案「手机与 NAS 的匹配率过低（已熔断）：隔离先暂停，重新扫描一次后可用」是**错的** ——
 * 这种情况扫一百次也不会好，用户会一直重扫。现在有数据就把数字和下一步说清楚。
 */
class NasIsolationFeedbackMatchRateTest {

    private fun report(aligned: Int, phone: Int, nas: Int) = BacklogReport(
        nasOnly = emptyList(),
        phoneOnlyCount = phone - aligned,
        phoneOnly = emptyList(),
        sizeMismatch = emptyList(),
        alignedCount = aligned,
        phoneTotal = phone,
        nasTotal = nas,
        block = BacklogBlock.MATCH_RATE_TOO_LOW
    )

    @Test
    fun `match rate block tells the numbers and what to do`() {
        val text = NasIsolationFeedback.blockedByScan(
            BacklogBlock.MATCH_RATE_TOO_LOW,
            report(aligned = 0, phone = 11, nas = 28455)
        )
        assertTrue("要有手机侧总数", text!!.contains("11 张"))
        assertTrue("要说对得上的张数", text.contains("只有 0 张"))
        assertTrue("要给百分比", text.contains("（0%）"))
        assertTrue("要指出多半是还没备份", text.contains("还没备份到 NAS"))
        assertFalse("不许再说「重新扫描一次后可用」——那种情况重扫也不会好", text.contains("重新扫描一次后可用"))
        // r799：`NasClient` 只有 list/stat/move/delete/collection，**没有 PUT**。
        // 原文案「先跑一次备份再扫描」会让用户去 App 里找备份按钮（找不到）。
        assertTrue("要说明本 App 不能上传", text.contains("不能上传"))
        assertFalse("不许写「先跑一次备份」——没有这个功能", text.contains("先跑一次备份"))
    }

    @Test
    fun `match rate block without data does not promise a rescan fixes it`() {
        // r799：无数据分支原本也说「重新扫描一次后可用」，同样会误导。
        val text = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW, null)!!
        assertTrue("要说明本 App 不能上传", text.contains("不能上传"))
        assertFalse("不许承诺重扫就能用", text.contains("重新扫描一次后可用"))
    }

    @Test
    fun `match rate block falls back to the old wording without data`() {
        val text = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW, null)
        assertTrue(text!!.contains("匹配率过低"))
    }

    @Test
    fun `other blocks keep their wording`() {
        assertTrue(
            NasIsolationFeedback.blockedByScan(BacklogBlock.SCAN_INCOMPLETE, report(0, 0, 0))!!
                .contains("本轮扫描不完整")
        )
        assertTrue(
            NasIsolationFeedback.blockedByScan(BacklogBlock.PHONE_SIDE_EMPTY, report(0, 0, 0))!!
                .contains("手机侧一项都没读到")
        )
        assertNull(NasIsolationFeedback.blockedByScan(null, report(10, 10, 10)))
    }
}
