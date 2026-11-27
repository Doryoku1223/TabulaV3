package com.liangqing.photos.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: sync-bugfix —— 两处「三写漏了一份载体」的回归。
 *
 * proposed / state / stickyBacklog 是同一份清单的三个载体，`currentBacklog` 依次读它们；
 * 漏写其中一份的症状是「清单页对了、图库四瓦片停在动作前」（或反过来），而且会随重启 /
 * 下一轮扫描自愈 —— 典型的「时好时坏」。
 *
 * 为什么只能钉结构、不能做行为断言：这两条路径都是 `NasSyncViewModel` 的 private suspend 函数，
 * 收尾逻辑绑在「NAS 上真的 MOVE 成功」之后，`withClient` 直接 new `WebDavNasClient`、
 * 没有可注入的 client 缝。曾试过用本机 WebDAV stub（裸 ServerSocket 回 201）+ Robolectric
 * 驱动真 VM：MOVE 确实走通了，但 VM 内 `cache.removeNasOnly()` 落的 Room 文件库在本机
 * Robolectric 下打不开（SQLITE_CANTOPEN，在 `setJournalMode` 就失败），整条收尾链根本走不完。
 * 要让它可测就得给产线加注入缝 —— 那已超出「只补漏掉的那个载体」的最小改动范围。
 *
 * 所以这里按 `NasUndoAndRestoreListTest` 的同一路数：切出函数体 / 成功分支，钉住
 * **每份载体都被写到、且用的是同一批 key**。漏写任何一份，断言就会红。
 */
class NasQuarantineCarrierSyncTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun viewModelSource(): String {
        val f = File(sourceRoot(), "com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue("找不到 NasSyncViewModel.kt", f.isFile)
        return f.readText()
    }

    @Test
    fun `direct quarantine unhooks the entry from all three carriers`() {
        val vm = viewModelSource()
        val body = vm.substringAfter("private suspend fun quarantineNasDirect(")
            .substringBefore("suspend fun undoNasQuarantine(")
        val success = body.substringAfter("is com.liangqing.photos.nas.NasOutcome.Success ->")
        assertTrue("锚点失效：没找到直搬的成功分支", success.isNotBlank())

        // 三份载体缺一不可：currentBacklog 首读 proposed，漏它 = 隔离完成后 NAS 独有里还在。
        assertTrue("直搬成功后必须摘 proposed（清单页 / currentBacklog 首读它）", success.contains("proposed = "))
        assertTrue("直搬成功后必须摘 stickyBacklog（图库四瓦片读它）", success.contains("stickyBacklog = "))
        assertTrue("Planned 态的 state 也要跟着摘", success.contains("updateState("))

        // 每份载体都必须用同一批 key 过滤，不能只摘一份、另一份漏过。
        assertEquals(
            "proposed / stickyBacklog / state 三处都要 hidingQuarantinedNas(keys)",
            3,
            Regex("hidingQuarantinedNas\\(keys\\)").findAll(success).count()
        )

        // 顺序也是行为：rememberForUndo 读的是 currentBacklog（proposed 优先），
        // 先留底再摘 —— 反过来的话撤销窗口里就取不到这一条，撤销后「两边都没有」。
        val rememberAt = success.indexOf("rememberForUndo(keys)")
        val removeAt = success.indexOf("proposed = ")
        assertTrue("成功分支里必须先 rememberForUndo(keys) 再摘 proposed", rememberAt >= 0 && rememberAt < removeAt)
    }

    @Test
    fun `partial clean on cancel unhooks both proposed and sticky backlog`() {
        val vm = viewModelSource()
        val body = vm.substringAfter("private suspend fun applyPartialClean(")
            .substringBefore("private suspend fun quarantineNasDirect(")
        val block = body.substringAfter("rememberForUndo(keys)")
        assertTrue("锚点失效：没找到 applyPartialClean 的摘除段", block.isNotBlank())

        assertTrue(
            "取消后清单页（proposed）要缩到真实剩量",
            block.contains("proposed = current.copy(backlog = current.backlog.hidingQuarantinedNas(keys))")
        )
        assertTrue(
            "取消路径走不到 markSynced()，stickyBacklog 必须在这里一起摘" +
                "（否则图库四瓦片的计数停在取消前）",
            block.contains("stickyBacklog = stickyBacklog?.hidingQuarantinedNas(keys)")
        )
    }

    @Test
    fun `cancel path actually reaches partial clean before rethrowing`() {
        // 前提（Bug 2 的可达性）：批量隔离被取消时 cleanBacklog 在 catch 里调 applyPartialClean，
        // 然后把 CancellationException 原样抛出 —— 正因如此，收尾的 markSynced() 永远不会执行。
        val vm = viewModelSource()
        val catchBlock = vm.substringAfter("catch (e: kotlinx.coroutines.CancellationException)")
            .substringBefore("updateState(SyncUiState.BacklogCleaned(report))")
        assertTrue("取消分支要调 applyPartialClean", catchBlock.contains("applyPartialClean("))
        assertTrue("取消必须原样抛出，不能被吞掉", catchBlock.contains("throw e"))
        assertTrue("取消路径不能顺手调 markSynced（它只在成功收尾里）", !catchBlock.contains("markSynced()"))
    }
}
