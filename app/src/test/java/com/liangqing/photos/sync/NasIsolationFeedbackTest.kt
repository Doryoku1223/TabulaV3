package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r486：隔离失败**必须说清楚原因**。
 *
 * 用户报障原文：「图库-nas清单-nas独有，选中图片进行操作、打开图片进行手势操作，
 * 都没法操作成功」。真机复现：隔离/上滑点了毫无反应（无 Toast、列表不动、无进度）。
 * 根因是 `NasSyncViewModel.cleanBacklog` 五条 `return` 分支全部静默。
 */
class NasIsolationFeedbackTest {

    @Test
    fun `三种熔断各有一句人话，且互不相同`() {
        val incomplete = NasIsolationFeedback.blockedByScan(BacklogBlock.SCAN_INCOMPLETE)
        val phoneEmpty = NasIsolationFeedback.blockedByScan(BacklogBlock.PHONE_SIDE_EMPTY)
        val lowMatch = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW)

        listOf(incomplete, phoneEmpty, lowMatch).forEach {
            assertNotNull("熔断必须给出原因，不能返回 null", it)
            assertTrue("原因至少 8 字，别写「失败」两个字打发人", (it as String).length >= 8)
            assertTrue("必须写明「隔离先暂停」，否则用户以为按钮坏了", it.contains("隔离"))
        }
        assertEquals("三种熔断的说法不能混", 3, setOf(incomplete, phoneEmpty, lowMatch).size)
    }

    @Test
    fun `没熔断时没有原因`() {
        assertNull("block == null 表示没熔断，不该硬造一句提示", NasIsolationFeedback.blockedByScan(null))
    }

    @Test
    fun `全失败与部分成功的说法必须区分`() {
        val allFailed = NasIsolationFeedback.result(quarantined = 0, movedPaths = 0, failures = 3)
        val partial = NasIsolationFeedback.result(quarantined = 2, movedPaths = 2, failures = 1)
        val ok = NasIsolationFeedback.result(quarantined = 2, movedPaths = 3, failures = 0)

        assertTrue("全失败要说「没成功」", allFailed.contains("没成功"))
        assertTrue("部分成功要如实说失败了几项", partial.contains("部分成功") && partial.contains("1"))
        assertTrue("全部成功要报张数与文件数", ok.contains("2") && ok.contains("3"))
        assertTrue("三种结论不能混成一句", setOf(allFailed, partial, ok).size == 3)
    }

    /**
     * 静态护栏（r486）：界面不许再自己判断 `canCleanUp` 然后吞掉点击。
     *
     * 真机实证：`onClick = { if (selected.isNotEmpty() && backlog?.canCleanUp == true) ... }`
     * 在熔断时整段不执行 ⇒ vm 的回执根本没机会发出来，用户看到的就是「点了没反应」。
     */
    @Test
    fun `清单页不再自己门控隔离点击`() {
        val file = File("src/main/java/com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue("找不到 CollectionPages.kt（工作目录应为 app/）", file.isFile)
        val src = file.readText()
        assertTrue(
            "批量「隔离」按钮不许再写 canCleanUp 门控 —— 交给 vm.cleanBacklog 判断并回执",
            !src.contains("selected.isNotEmpty() && backlog?.canCleanUp == true")
        )
        assertTrue(
            "查看器上滑不许再传 `if (canIsolateHere) ... else null` —— 熔断时手势会整段消失",
            !src.contains("onDeleteEntry = if (canIsolateHere)")
        )
    }

    /** 静态护栏：查看器必须按屏幕显示顺序构造（真机实证点第一格打开第 1865 张）。 */
    @Test
    fun `查看器按显示顺序翻页`() {
        val src = File("src/main/java/com/liangqing/photos/ui/CollectionPages.kt").readText()
        assertTrue(
            "NAS 独有/手机独有/大小不同三页都要有 viewingOrder",
            Regex("var viewingOrder by remember").findAll(src).count() >= 3
        )
        val screen = File("src/main/java/com/liangqing/photos/ui/CollectionScreen.kt").readText()
        assertTrue(
            "onOpen 必须把当前显示顺序传给调用方",
            // r861：shown 收进 CollectionDerived 后写法变成 derived.shown，两种都接受。
            Regex("onOpen\\(id, rect, (?:derived\\.)?shown\\.map \\{ it\\.id \\}\\)").containsMatchIn(screen)
        )
    }
}
