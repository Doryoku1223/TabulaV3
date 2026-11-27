package com.liangqing.photos.sync

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r784（真机实测：备用机手机侧 11 张照片一张都没备份到 NAS，匹配率 0% ⇒ 熔断）。
 *
 * 原文案「手机与 NAS 的匹配率过低（已熔断）：隔离先暂停，重新扫描一次后可用」是**错的** ——
 * 这种情况扫一百次也不会好，用户会一直重扫。现在有数据就把数字和下一步说清楚。
 *
 * task: feedback-blocked-i18n —— 文案迁进资源后，数字改钉「格式化参数」，
 * 措辞改读 `strings_nas_sync.xml`（纯 JVM 测试拿不到 Context，拼不出整句）。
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

    private fun value(name: String): String =
        Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(File("src/main/res/values/strings_nas_sync.xml").readText())
            ?.groupValues?.get(1)
            ?: error("资源里找不到 $name")

    @Test
    fun `match rate block tells the numbers and what to do`() {
        val text = NasIsolationFeedback.blockedByScan(
            BacklogBlock.MATCH_RATE_TOO_LOW,
            report(aligned = 0, phone = 11, nas = 28455)
        )!!
        assertEquals(R.string.nasx_isolation_blocked_match_low_data, text.resId)
        // 参数顺序 = 手机总数 / 对得上张数 / 百分比
        assertEquals(listOf<Any>(11, 0, 0), text.args)

        val body = value("nasx_isolation_blocked_match_low_data")
        assertTrue("要有手机侧总数", body.contains("%1\$d 张"))
        assertTrue("要说对得上的张数", body.contains("只有 %2\$d 张"))
        assertTrue("要给百分比", body.contains("（%3\$d%%）"))
        assertTrue("要指出多半是还没备份", body.contains("还没备份到 NAS"))
        assertFalse("不许再说「重新扫描一次后可用」——那种情况重扫也不会好", body.contains("重新扫描一次后可用"))
        // r799：`NasClient` 只有 list/stat/move/delete/collection，**没有 PUT**。
        // 原文案「先跑一次备份再扫描」会让用户去 App 里找备份按钮（找不到）。
        assertTrue("要说明本 App 不能上传", body.contains("不能上传"))
        assertFalse("不许写「先跑一次备份」——没有这个功能", body.contains("先跑一次备份"))
    }

    @Test
    fun `match rate block without data does not promise a rescan fixes it`() {
        // r799：无数据分支原本也说「重新扫描一次后可用」，同样会误导。
        val text = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW, null)!!
        assertEquals(R.string.nasx_isolation_blocked_match_low, text.resId)
        assertTrue("无数据分支不带参数", text.args.isEmpty())

        val body = value("nasx_isolation_blocked_match_low")
        assertTrue("要说明本 App 不能上传", body.contains("不能上传"))
        assertFalse("不许承诺重扫就能用", body.contains("重新扫描一次后可用"))
    }

    @Test
    fun `match rate block falls back to the old wording without data`() {
        val text = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW, null)
        assertEquals(R.string.nasx_isolation_blocked_match_low, text?.resId)
        assertTrue(value("nasx_isolation_blocked_match_low").contains("匹配率过低"))
    }

    @Test
    fun `other blocks keep their wording`() {
        assertEquals(
            R.string.nasx_isolation_blocked_scan_incomplete,
            NasIsolationFeedback.blockedByScan(BacklogBlock.SCAN_INCOMPLETE, report(0, 0, 0))?.resId
        )
        assertEquals(
            R.string.nasx_isolation_blocked_phone_empty,
            NasIsolationFeedback.blockedByScan(BacklogBlock.PHONE_SIDE_EMPTY, report(0, 0, 0))?.resId
        )
        assertTrue(
            "本轮扫描不完整那句不能混成匹配率过低",
            value("nasx_isolation_blocked_scan_incomplete").contains("本轮扫描不完整")
        )
        assertTrue(
            "手机侧空那句要写明没读到 + 查权限",
            value("nasx_isolation_blocked_phone_empty").contains("手机侧一项都没读到")
        )
        assertNull(NasIsolationFeedback.blockedByScan(null, report(10, 10, 10)))
    }
}
