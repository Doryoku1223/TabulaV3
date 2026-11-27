package com.liangqing.photos.ui

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r780 —— 真机实测才挖出来的两个病根，这轮把它们钉死。
 *
 * **病根一（UI 侧，自取消的协程）**：隔离区页那两个「把结果交给另一个 ViewModel」的桥接
 * effect，key 里带着**自己会取走的状态**（`restoredForSync` / `pendingDeckRestored`）。
 * `takeRestoredForSync()` / `consumeDeckRestored()` 一清空就触发重组 ⇒ 本协程在下一个挂起点
 * 被取消 ⇒ 里面的网络合并、MediaStore 查询全部半路死掉。
 * 真机证据：还原后日志里连一行 `quarantine restore by path` 都没有，「手机上也要恢复吗」也永不弹。
 *
 * **病根二（数据侧，剪枝自顶向下）**：扫描快照剪枝从父目录往下判 —— 父目录 mtime 没变就被整棵
 * 剪掉、回放旧快照。这时只失效**子目录**等于没失效（那一层根本不会被走到）。
 * 真机证据：还原一个文件后下拉重扫 `visited=1 pruned=318`，Depth:0 查得到文件、扫描却看不见
 * ⇒ 用户看到的「刷新就没了」。
 */
class QuarantineSyncRootCauseTest {

    @Test
    fun `bridge effects must not do suspend work inside the effect that consumes their own key`() {
        val page = SourceScan.sourceOf("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue(
            "还原桥接要先把值取出来，再在页面级 scope 里干活（否则一取就被取消）",
            page.contains("restoreScope.launch { nasVm.restoreQuarantinedEntries(pending) }")
        )
        assertTrue(
            "「手机上也要恢复吗」的桥接同理",
            page.contains("restoreScope.launch { vm.offerPhoneRestore(items) }")
        )
        assertFalse(
            "不许再在 effect 体里直接 await 一个会清空 key 的挂起调用",
            page.contains("nasVm.restoreQuarantinedEntries(vm.takeRestoredForSync())")
        )
        assertFalse(
            "同上",
            page.contains("vm.offerPhoneRestore(nasVm.consumeDeckRestored())")
        )
    }

    @Test
    fun `snapshot invalidation must walk up the ancestor chain`() {
        val cache = SourceScan.sourceOf("com/liangqing/photos/cache/NasScanSnapshotCache.kt")
        assertTrue("失效要能接收「边界根」参数", cache.contains("roots: Collection<String> = emptyList()"))
        assertTrue("要往祖先方向逐级失效", cache.contains("if (boundaries.any { it == dir }) break"))
        assertTrue("边界为空时退回老行为（只失效父目录）", cache.contains("val maxLevels = if (boundaries.isEmpty()) 1 else 64"))

        // 同 NasRestoreInvalidationTest：失效入口在 r913 从 VM 搬到了 NasQuarantineRecoveryActions，
        // 钉单文件的断言会随每次搬家误报。钉「全 app 里存在」才是在钉行为。
        val allApp = SourceScan.allAppSources()
        assertTrue(
            "要有统一的失效入口",
            allApp.contains("fun invalidateSnapshots(paths: Set<String>)")
        )
        // 钉**函数体**而不是全 app 搜字符串：r914 初版用的是 allApp.contains(...)，
        // 那太松 —— 实现体里丢了这个符号、而仓库别的文件（注释/别的类）里恰好还有，断言照样绿。
        // 用 funBodyOf 切片后才真的钉住「失效入口必须把隔离区根算进边界」。
        val rootBodies = SourceScan.funBodyOf("fun invalidateSnapshots(paths: Set<String>)")
        assertTrue(
            "失效入口必须存在（找不到函数体）",
            rootBodies.isNotBlank()
        )
        assertTrue(
            "边界要带上隔离区根（隔离区可能在备份根之外）",
            rootBodies.contains("quarantineRoot()") || rootBodies.contains("configuredQuarantineRoot()")
        )
        assertTrue(
            "边界也要带上备份根（只算隔离区根会让备份根下的祖先链断掉）",
            rootBodies.contains("photosRoot()")
        )
        // 全 app 只允许一处直接碰 cache（NasSyncViewModel 里那个匿名对象实现）；
        // 其余一律走 invalidateSnapshots 包装，否则又要漏祖先链 = 「刷新就没了」。
        val direct = Regex("scanSnapshots\\.invalidatePaths\\(").findAll(allApp).count()
        assertEquals("全 app 只剩唯一落点可以直接调 cache，其它一律走 invalidateSnapshots", 1, direct)
    }

    /**
     * r788（真机实测）：隔离区上滑把照片推进待删队列后，待删条被**查看器整块盖住** ——
     * 「撤销 / 提交」都点不到，而按返回会 `leaveWithCommit()` 静默提交删除（r358 用户拍板不改）。
     * 修法只能是「队列一非空就退回宫格」，让待删条够得着。
     */
    @Test
    fun `staging a delete closes the viewer so the commit bar is reachable`() {
        val page = SourceScan.sourceOf("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue(
            "待删队列非空时必须自动退出查看器",
            page.contains("LaunchedEffect(vm.staged.size)") &&
                page.contains("if (!vm.staged.isEmpty && viewing != null) viewing = null")
        )
        assertTrue(
            "「离开=提交」是用户 r358 拍板，不许悄悄改成取消",
            page.contains("vm.leaveWithCommit()")
        )
    }
}
