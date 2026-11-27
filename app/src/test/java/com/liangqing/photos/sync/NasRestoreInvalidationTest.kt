package com.liangqing.photos.sync

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r773/r774 护栏：三条「还原/撤销后刷新就没了」的根因修复不许回潮。
 *
 * 根因：还原/撤销把文件 MOVE 回 originPath 后，只失效隔离目录的扫描快照、没失效原目录 ⇒
 * 下轮扫描按旧 mtime 跳过原目录、文件看不见（但没丢）。修复=还原/撤销后失效**原目录**。
 *
 * 另外钉住：牌堆下滑还原后把条目转交隔离区页问「手机上也要恢复吗」；查看器上滑后不关、
 * 靠列表收缩翻下一张（dismissOnTap 闸门）；手机独有匹配补 MediaStore id 兜底。
 */
class NasRestoreInvalidationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String = File(sourceRoot(), path).also {
        assertTrue("找不到源文件 $path", it.isFile)
    }.readText()

    /**
     * 全 app 源码拼成一个串。
     *
     * 为什么不用 `source(".../NasSyncViewModel.kt")`：这几条断言钉的"撤销/还原必须同时失效原目录"
     * 是**行为**，不是"某个文件里必须出现某句话"。而这个仓库正在一轮轮把 VM 拆成专属类
     * （NasDuplicateActions / NasBacklogConvergenceActions / NasQuarantineRecoveryActions），
     * 每搬一次，钉文件的断言就红一次 —— 三次连续红都是这个原因。
     *
     * 钉「全 app 里存在」既保留了反回归能力（删了这句就红），又不会因为搬家误报。
     */
    private fun allAppSources(): String = sourceRoot().walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .joinToString("\n") { it.readText() }

    @Test
    fun `undo and restore invalidate the ORIGIN directory snapshot`() {
        val all = allAppSources()
        assertTrue(
            "牌堆撤销必须同时失效 originPath（只失效 quarantinePath = 刷新又消失）",
            all.contains("setOf(move.quarantinePath, move.originPath)")
        )
        assertTrue(
            "隔离区下滑还原必须失效 restorePath 原目录",
            all.contains("setOf(item.primaryNasPath ?: \"\", restorePath)")
        )
        assertTrue(
            "隔离区批量还原必须失效各 originalPath 原目录",
            all.contains("items.map { it.originalPath.value }")
        )
    }

    @Test
    fun `deck restore hands the item to the quarantine page for phone prompt`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue("下滑还原成功后必须 set pendingDeckRestored", vm.contains("pendingDeckRestored = listOf(quarantined)"))
        val qscreen = source("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue("隔离区页必须消费 pendingDeckRestored 去问手机恢复",
            qscreen.contains("restoreScope.launch { vm.offerPhoneRestore(items) }"))
        val qvm = source("com/liangqing/photos/app/QuarantineViewModel.kt")
        assertTrue("QuarantineViewModel 必须有 offerPhoneRestore", qvm.contains("suspend fun offerPhoneRestore("))
    }

    @Test
    fun `nas viewer keeps open on isolate and gates tap-to-dismiss while undo shows`() {
        val pages = source("com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue("NAS 查看器必须传 dismissOnTap = !receiptUndoable",
            pages.contains("dismissOnTap = !receiptUndoable"))
        val viewer = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        assertTrue("查看器必须有 dismissOnTap 参数", viewer.contains("dismissOnTap: Boolean = true"))
        assertTrue("点按关闭必须受 dismissOnTap 闸门", viewer.contains("&& dismissOnTap"))
    }

    @Test
    fun `phone-only deck matches by MediaStore id as fallback`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue("PHONE_ONLY 匹配必须有 MediaStore id 兜底（否则退化成 DeckItem.Nas、下滑归类被关）",
            deck.contains("mediaStoreIdOf(it) == img.id.toString()"))
    }
}
