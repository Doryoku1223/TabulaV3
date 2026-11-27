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

    /** 资源目录（`src/main/res`）下的文件：与 [sourceRoot] 同源定位（java 目录的兄弟目录）。 */
    private fun resource(path: String): String {
        val f = File(sourceRoot().parentFile, "res/$path")
        assertTrue("找不到资源文件 $path", f.isFile)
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
        // task: i18n-deck-gallery —— 文案已迁进资源池，锚点从 Kotlin 字面量下沉到
        // 资源键 + values/strings_deck_gallery.xml 的**值**：语义不变，仍是
        // "这枚按钮的无障碍说明还是「清理原图」"。
        assertTrue(
            "清理原图按钮要在图库顶栏且走资源键",
            block.contains("contentDescription = stringResource(R.string.deck_gallery_action_cleanup_source_images)")
        )
        assertTrue(
            "资源值仍须是「清理原图」",
            resource("values/strings_deck_gallery.xml")
                .contains("name=\"deck_gallery_action_cleanup_source_images\">清理原图<")
        )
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
        // task: step3 —— 撤销栈 / 还原回收整块搬进 NasQuarantineRecoveryActions；
        // 宿主保留同名转调，函数体锚点换到新文件。
        val recovery = source("com/liangqing/photos/app/NasQuarantineRecoveryActions.kt")
        assertTrue("要有「以磁盘为准」的兜底重扫", vm.contains("private fun repairBacklogFromDisk()"))
        // r779（用户实测「撤销/还原后不立即呈现，过一会儿又出现在正确的位置」）：
        // 立即性只能来自「按路径问磁盘」，整轮重扫是兜底 —— 顺序不能反。
        assertTrue("要有路径级合并（一个目录一次 Depth:1）", vm.contains("mergeRestoredPaths("))

        val undo = recovery.substringAfter("suspend fun undoNasQuarantine()")
            .substringBefore("private companion object")
        assertTrue("撤销要按路径当场合并", undo.contains("mergeRestoredPaths(client, restoredPaths)"))
        assertTrue("撤销成功后仍要有兜底重扫（路径合并取不到料时）", undo.contains("repairBacklogFromDisk()"))
        assertTrue(
            "兜底重扫必须写在路径合并**之后**，否则用户还是等几秒",
            undo.indexOf("mergeRestoredPaths(") < undo.indexOf("repairBacklogFromDisk()")
        )

        val restore = recovery.substringAfter("suspend fun restoreQuarantinedEntries(")
            .substringBefore("suspend fun undoNasQuarantine()")
        assertTrue("还原要按路径当场合并", restore.contains("mergeRestoredPaths(client, restoredPaths)"))
        assertTrue("还原也要有兜底重扫", restore.contains("repairBacklogFromDisk()"))
        assertTrue(
            "还原的路径合并必须在拼留底之前",
            restore.indexOf("mergeRestoredPaths(") < restore.indexOf("val restored = items.mapNotNull")
        )

        val deckRestore = vm.substringAfter("suspend fun restoreFromDeckQuarantine(")
            .substringBefore("suspend fun disposeFromDeck(")
        assertTrue("牌堆放回后也要按路径当场合并", deckRestore.contains("mergeRestoredPaths(client, listOf(restorePath))"))
        assertTrue("牌堆放回同样保留兜底重扫", deckRestore.contains("repairBacklogFromDisk()"))
    }

    /**
     * r779：路径级合并**必须**用「单文件 Depth:0」，不许用「列父目录」。
     *
     * 依据：`WebDavNasClient.listDirectory` 的注释写明 Camera/ 单响应实测 13.9MB ——
     * 拿它确认一张照片回没回来，等于又扫一遍目录，用户感知就是「过一会儿才出现」。
     */
    @Test
    fun `path merge must use single file stat instead of listing the parent directory`() {
        // task: step3 —— 函数体已搬进 NasQuarantineRecoveryActions。
        val recovery = source("com/liangqing/photos/app/NasQuarantineRecoveryActions.kt")
        val merge = recovery.substringAfter("suspend fun mergeRestoredPaths(")
            .substringBefore("suspend fun undoNasQuarantine()")
        assertTrue("要按路径逐个问磁盘", merge.contains("client.stat("))
        assertFalse("不许在合并里列目录（大目录 13.9MB）", merge.contains("listDirectory("))

        val iface = source("com/liangqing/photos/nas/NasClient.kt")
        assertTrue("接口要有单文件查询", iface.contains("suspend fun stat(path: NasPath): NasItem?"))
        assertTrue(
            "默认实现必须保留（否则测试里十几个假客户端全要改）",
            iface.contains("val listing = listDirectory(path.parent())")
        )

        val webdav = source("com/liangqing/photos/nas/WebDavNasClient.kt")
        val stat = webdav.substringAfter("override suspend fun stat(path: NasPath)")
            .substringBefore("override suspend fun move(")
        assertTrue("真机实现必须是 Depth:0", stat.contains(".header(\"Depth\", \"0\")"))
        assertFalse("真机实现不许退化成 Depth:1", stat.contains(".header(\"Depth\", \"1\")"))
    }
}
