package com.liangqing.photos.sync

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r487 护栏：NAS 独有清单里的「幽灵条目」只能按最保守的口径摘除。
 *
 * 真机背景：最新三条（WeixinWork/2026-10 两张、QuarkScan/2026-10 一张）在 NAS 原路径
 * PROPFIND 全 404、但都躺在隔离区里，而 nas_dir_snapshot_file 仍记着它们 ⇒
 * 缩略图灰格、隔离 MOVE 也 404。清理动作绝不能把「网络抖动 / 权限问题」误判成已删除。
 */
class NasStaleEntriesTest {

    private fun item(key: String, vararg paths: String) =
        NasOnlyItem(Identity(key), paths.toList(), sizeBytes = 100L)

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String = File(sourceRoot(), path).readText()

    @Test
    fun `directories are deduplicated and blank ones dropped`() {
        val items = listOf(
            item("a", "/root/DCIM/2026-10/a.jpg", "/root/DCIM/2026-10/a2.jpg"),
            item("b", "/root/DCIM/2026-10/b.jpg"),
            item("c", "/root/Pictures/c.jpg"),
            item("d", "no-slash.jpg")
        )
        assertEquals(listOf("/root/DCIM/2026-10", "/root/Pictures"), NasStaleEntries.directoriesOf(items))
        assertEquals("/root/DCIM", NasStaleEntries.parentOf("/root/DCIM/2026-10"))
        assertEquals("a.jpg", NasStaleEntries.fileNameOf("/root/DCIM/2026-10/a.jpg"))
    }

    @Test
    fun `a single missing copy is pruned`() {
        val items = listOf(item("gone", "/root/DCIM/2026-10/gone.jpg"))
        val listed = mapOf("/root/DCIM/2026-10" to setOf("kept.jpg"))
        assertEquals(setOf("gone"), NasStaleEntries.keysToPrune(items, listed, emptySet()))
    }

    @Test
    fun `all copies must be confirmed missing`() {
        val items = listOf(
            item("split", "/root/DCIM/2026-10/a.jpg", "/root/Pictures/a.jpg")
        )
        val listed = mapOf(
            "/root/DCIM/2026-10" to setOf("other.jpg"),
            "/root/Pictures" to setOf("a.jpg")
        )
        assertTrue("同一身份还有一个副本在 NAS 上，整条必须保留",
            NasStaleEntries.keysToPrune(items, listed, emptySet()).isEmpty())
    }

    @Test
    fun `unknown directories always keep their items`() {
        val items = listOf(item("maybe", "/root/DCIM/2026-10/maybe.jpg"))
        val listed = mapOf("/root/DCIM/2026-10" to setOf("other.jpg"))
        assertTrue(NasStaleEntries.keysToPrune(items, listed, setOf("/root/DCIM/2026-10")).isEmpty())
        assertTrue("目录压根没列到也不能当成文件不存在",
            NasStaleEntries.keysToPrune(items, emptyMap(), emptySet()).isEmpty())
        assertTrue("空路径条目一律保留",
            NasStaleEntries.keysToPrune(listOf(item("blank", "")), listed, emptySet()).isEmpty())
    }

    @Test
    fun `pathsOf returns only the pruned entries and drives snapshot invalidation`() {
        val items = listOf(
            item("gone", "/root/DCIM/2026-10/gone.jpg", "/root/Pictures/gone2.jpg"),
            item("kept", "/root/DCIM/2026-10/kept.jpg")
        )
        val paths = NasStaleEntries.pathsOf(items, setOf("gone"))
        assertEquals(setOf("/root/DCIM/2026-10/gone.jpg", "/root/Pictures/gone2.jpg"), paths)
        assertTrue(NasStaleEntries.pathsOf(items, emptySet()).isEmpty())
    }

    @Test
    fun `result messages distinguish cleaned skipped and clean outcomes`() {
        // task: i18n-batch2 —— 文案已进资源（nse_result_*）；这里钉「四种结局各用哪条键、传什么数」。
        val a = NasStaleEntries.result(3, 0)
        val b = NasStaleEntries.result(3, 2)
        val c = NasStaleEntries.result(0, 2)
        val d = NasStaleEntries.result(0, 0)
        assertEquals(4, setOf(a.resId, b.resId, c.resId, d.resId).size)
        assertEquals(com.tabula.v3.R.string.nse_result_pruned, a.resId)
        assertEquals(listOf(3), a.args)
        assertEquals(com.tabula.v3.R.string.nse_result_pruned_partial, b.resId)
        assertEquals(listOf(3, 2), b.args)
        assertEquals(com.tabula.v3.R.string.nse_result_unknown_dirs, c.resId)
        assertEquals(com.tabula.v3.R.string.nse_result_clean, d.resId)
    }

    @Test
    fun `snapshot invalidation stays wired into successful isolation and prune`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        // task: step2 —— 失效条目核对整块搬进 NasBacklogConvergenceActions（清单收敛），
        // 护栏锚点跟着换文件；隔离路径的 invalidateSnapshots(movedPaths) 仍留在 VM。
        val convergence = source("com/liangqing/photos/app/NasBacklogConvergenceActions.kt")
        assertTrue("隔离成功后必须同步目录快照（r780 起走 invalidateSnapshots：祖先链一起失效）",
            vm.contains("invalidateSnapshots(movedPaths)"))
        assertTrue("清理动作必须调 NasStaleEntries.keysToPrune（不许绕过安全判据）",
            convergence.contains("NasStaleEntries.keysToPrune(items, listed, unknown)"))
        assertTrue("清理后必须删缓存行，重启 App 不能又摆出来",
            vm.contains("cache.removeNasOnly(keys)"))

        val snapshot = source("com/liangqing/photos/cache/NasScanSnapshotCache.kt")
        assertTrue("快照 DAO 缺 deleteFilesByPaths", snapshot.contains("DELETE FROM nas_dir_snapshot_file WHERE scopeKey = :scopeKey AND path IN (:paths)"))
        assertTrue("快照 DAO 缺 invalidateDirs（mtime 置 0 才会强制重列）",
            snapshot.contains("UPDATE nas_dir_snapshot SET mtimeMillis = 0"))

        val cache = source("com/liangqing/photos/cache/NasBacklogCache.kt")
        assertTrue("清单缓存缺按 key 精确删除（整份重写会把缓存时间刷成新鲜）",
            cache.contains("DELETE FROM nas_backlog_item WHERE key IN (:keys)"))
    }
}
