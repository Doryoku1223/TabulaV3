package com.liangqing.photos.sync

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r775 护栏：扫描收尾后必须自动核对「失效条目」，不许只停留在「缓存恢复一次性」与
 * 「进页自动补扫成功」两条脆弱路径（用户报障：「NAS 独有失效条目核对没随扫描自动核对」）。
 */
class NasAutoPruneAfterScanTest {

    @Test
    fun `scan completion triggers stale-entry verification`() {
        // 行为断言：扫描收尾必须自动核对失效条目。全 app 扫 —— 收尾逻辑正在从 VM 往专属类搬，
        // 钉 NasSyncViewModel.kt 的话每搬一次就误报一次。
        val all = SourceScan.allAppSources()
        assertTrue("必须有 autoPruneAfterScan() 调用（扫描收尾核对）",
            all.contains("autoPruneAfterScan()"))
        assertTrue("必须有 autoPruneAfterScan 定义",
            all.contains("fun autoPruneAfterScan("))
        // 调用必须发生在扫描收尾（recordScanReport 附近），而不是别处。
        // 顺序只能在**那个函数体**里判：全 app 的首个 indexOf 会受文件拼接顺序影响。
        val scanTail = SourceScan.funBodyOf("private fun scanAndPlanInternal(")
        assertTrue(
            "autoPruneAfterScan() 应紧邻扫描收尾（recordScanReport）之前",
            scanTail.indexOf("autoPruneAfterScan()") in 0 until scanTail.indexOf("recordScanReport()")
        )
        // r775 用户拍板：核对是 metadata-only，不再按计费网络跳过。
        assertTrue(
            "核对不应再按计费网络跳过（用户拍板去掉计费闸）",
            !all.contains("skip auto-prune after scan: metered") &&
                !all.contains("skip auto-prune: metered network")
        )
    }
}
