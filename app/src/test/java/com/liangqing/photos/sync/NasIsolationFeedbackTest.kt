package com.liangqing.photos.sync

import com.tabula.v3.R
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
 *
 * task: feedback-blocked-i18n —— 带参文案迁进资源后，这里改为断言「资源键 + 格式化参数」
 * （纯 JVM 测试没有 Context，拼不出整句；键与参数相同即等价于原来那句相同），
 * 措辞类护栏改为直接读 `strings_nas_sync.xml`（同 `ScopeScanCopyTest` 的做法）。
 */
class NasIsolationFeedbackTest {

    private fun source(path: String): String = File("src/main/$path").readText()

    /** 取一条资源的中文原文，用来钉住「这句必须还在、且语义没跑偏」。 */
    private fun value(name: String): String =
        Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(source("res/values/strings_nas_sync.xml"))
            ?.groupValues?.get(1)
            ?: error("资源里找不到 $name")

    @Test
    fun `三种熔断各有一句人话，且互不相同`() {
        val incomplete = NasIsolationFeedback.blockedByScan(BacklogBlock.SCAN_INCOMPLETE)
        val phoneEmpty = NasIsolationFeedback.blockedByScan(BacklogBlock.PHONE_SIDE_EMPTY)
        val lowMatch = NasIsolationFeedback.blockedByScan(BacklogBlock.MATCH_RATE_TOO_LOW)

        listOf(incomplete, phoneEmpty, lowMatch).forEach {
            assertNotNull("熔断必须给出原因，不能返回 null", it)
            assertTrue("必须走资源键（英文环境才能换文案）", it!!.resId != 0)
        }
        assertEquals(
            "三种熔断的说法不能混",
            3,
            setOfNotNull(incomplete?.resId, phoneEmpty?.resId, lowMatch?.resId).size
        )
        // 措辞护栏：三句都要写明「隔离先暂停」，否则用户以为按钮坏了。
        listOf(
            "nasx_isolation_blocked_scan_incomplete",
            "nasx_isolation_blocked_phone_empty",
            "nasx_isolation_blocked_match_low"
        ).forEach {
            assertTrue("$it 必须写明「隔离先暂停」", value(it).contains("隔离先暂停"))
        }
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

        // 全失败：只说失败数，不说「已移入 N 项」。
        assertEquals(R.string.nasx_isolation_result_all_failed, allFailed.resId)
        assertEquals(listOf<Any>(3), allFailed.args)
        // 部分成功：两个数字都要如实带上。
        assertEquals(R.string.nasx_isolation_result_partial, partial.resId)
        assertEquals(listOf<Any>(2, 1), partial.args)
        // 全部成功：报张数与文件数。
        assertEquals(R.string.nasx_isolation_result_ok, ok.resId)
        assertEquals(listOf<Any>(2, 3), ok.args)
        assertEquals(
            "三种结论不能混成一句",
            3,
            setOf(allFailed.resId, partial.resId, ok.resId).size
        )
        // 全失败的说法里不许出现「已移入隔离区」——那会让用户以为搬成功了。
        assertTrue(
            "全失败不能说「移入隔离区」",
            !value("nasx_isolation_result_all_failed").contains("移入隔离区")
        )
        assertTrue(
            "成功那句话要留下去哪儿还原的提示",
            value("nasx_isolation_result_ok").contains("隔离区还原")
        )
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
