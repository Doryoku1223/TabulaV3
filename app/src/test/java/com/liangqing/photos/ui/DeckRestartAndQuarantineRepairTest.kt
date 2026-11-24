package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r778 的三条用户报障（都是「按钮/入口看着在、其实不通」这一类）：
 *
 * ① 「牌堆选的张数少时，完成页『再来一组』点不了」——
 *    真根因：`NasDeckScreen.onRestartBatch` 是**默认空实现**，`DeckScreen` 从来没传过；
 *    手机牌堆侧 `startNewBatch` 清完 seen 仍没货时也没有出口。
 *    现在：接线 + 没货时自动把整理范围放大到全局（用户拍板「自动调整到全局整理」）。
 *
 * ② 「手机图库右上角那枚清理原图图标跟搜索/设置不统一」——
 *    真根因：底色/图标硬编码 `0xFFFF9500`（不在 LqColor 色票里），同排只有它是橘的。
 *    现在：与搜索/设置/隐藏同一套 `buttonBgColor` + `buttonIconColor`。
 *
 * ③ 「NAS 独有 ↔ 隔离区联动依旧」——
 *    撤销与还原是两条**独立**合并路径，却同时回不来 ⇒ 病根在「清单增量 vs 磁盘真相」。
 *    现在：两条路径收尾都以磁盘为准重扫一次（快照已失效，只重列相关目录）。
 */
class DeckRestartAndQuarantineRepairTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `nas deck restart batch is actually wired`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        val call = deck.substringAfter("com.liangqing.photos.ui.NasDeckScreen(")
            .substringBefore("else -> {")
        assertTrue(
            "完成页「再来一组」必须接线 —— 以前它是默认空实现，按钮能点但什么都不发生（r778 用户报障）",
            call.contains("onRestartBatch = { startNasCleanup(true) }")
        )
        assertTrue(
            "startNasCleanup 要能表达「没货就放大范围」",
            deck.contains("val startNasCleanup: (Boolean) -> Unit = { widenIfEmpty ->")
        )
        assertTrue(
            "整理范围页自己点「开始整理」不许替用户放大范围",
            deck.contains("startNasCleanup(false)")
        )
    }

    @Test
    fun `both decks widen the scope to global when the current one runs dry`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue(
            "手机牌堆：清 seen 仍没货 ⇒ 重置整理范围到全局再来一次",
            deck.contains("if (newBatch.isEmpty() && !cleanupScope.isDefault) {")
        )
        assertTrue(
            "图集/月份专清清完之后不许再回一个点不动的完成页",
            deck.contains("fun fallbackToGlobal(): Boolean") ||
                deck.contains("suspend fun fallbackToGlobal(): Boolean")
        )
        assertTrue(
            "NAS 牌堆：清 seen 仍没货 ⇒ 四类清单全选再来一次",
            deck.contains("if (nasItems.isEmpty() && widenIfEmpty && local.selectedNasKinds != allNasKinds) {")
        )
    }

    @Test
    fun `cleanup source images icon uses the same tokens as search and settings`() {
        val grid = source("com/tabula/v3/ui/screens/DeckGalleryGrid.kt")
        val block = grid.substringAfter("// 清理原图按钮（有待清理的原图时显示）")
            .substringBefore("// r555")
        assertTrue("清理原图按钮要在图库顶栏", block.contains("contentDescription = \"清理原图\""))
        assertTrue("底色要走主题 token", block.contains("backgroundColor = buttonBgColor"))
        assertTrue("图标色要走主题 token", block.contains("iconColor = buttonIconColor"))
        assertFalse(
            "不许再硬编码橘色作为**实参**（不在 LqColor 色票里，且同排只有它长得不一样）",
            block.contains("Color(0xFFFF9500)")
        )
    }

    @Test
    fun `undo and restore repair the backlog from disk`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue("要有「以磁盘为准」的修复入口", vm.contains("private fun repairBacklogFromDisk()"))

        val undo = vm.substringAfter("suspend fun undoNasQuarantine()")
            .substringBefore("private suspend fun deleteQuarantinedNas")
        assertTrue("撤销成功后要重扫校一次", undo.contains("repairBacklogFromDisk()"))

        val restore = vm.substringAfter("suspend fun restoreQuarantinedEntries(")
            .substringBefore("suspend fun undoNasQuarantine()")
        assertTrue("还原合并后要重扫校一次", restore.contains("repairBacklogFromDisk()"))
        // 「拼不出条目就 return」那条分支必须先校一次再返回（顺序判据，避开换行符差异）。
        val emptyBranch = restore.indexOf("if (restored.isEmpty())")
        val firstRepair = restore.indexOf("repairBacklogFromDisk()")
        assertTrue(
            "拼不出条目时也不许直接 return —— 那正是「两边都不见了」的成因",
            emptyBranch >= 0 && firstRepair > emptyBranch
        )

        val deckRestore = vm.substringAfter("suspend fun restoreFromDeckQuarantine(")
            .substringBefore("suspend fun disposeFromDeck(")
        assertTrue("牌堆里放回隔离区条目后也要校一次", deckRestore.contains("repairBacklogFromDisk()"))
    }
}
