package com.liangqing.photos.sync

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r775 护栏：扫描收尾后必须自动核对「失效条目」，不许只停留在「缓存恢复一次性」与
 * 「进页自动补扫成功」两条脆弱路径（用户报障：「NAS 独有失效条目核对没随扫描自动核对」）。
 */
class NasAutoPruneAfterScanTest {

    private fun source(path: String): String {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")
        val f = File(root, path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `scan completion triggers stale-entry verification`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue("必须有 autoPruneAfterScan() 调用（扫描收尾核对）",
            vm.contains("autoPruneAfterScan()"))
        assertTrue("必须有 autoPruneAfterScan 定义",
            vm.contains("private fun autoPruneAfterScan("))
        // 调用必须发生在扫描收尾（recordScanReport 附近），而不是别处。
        val call = vm.indexOf("autoPruneAfterScan()")
        val record = vm.indexOf("recordScanReport()")
        assertTrue(
            "autoPruneAfterScan() 应紧邻扫描收尾（recordScanReport）之前",
            call in 0 until record
        )
        // r775 用户拍板：核对是 metadata-only，不再按计费网络跳过。
        assertTrue(
            "核对不应再按计费网络跳过（用户拍板去掉计费闸）",
            !vm.contains("skip auto-prune after scan: metered") &&
                !vm.contains("skip auto-prune: metered network")
        )
    }
}
