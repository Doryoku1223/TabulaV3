package com.liangqing.photos.app

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r765（用户报障①：「NAS 独有 → 大图上滑隔离 → 撤销 → 提示成功，可 NAS 独有清单里没有、隔离区里也没有」，
 * 用户明确说「这个问题之前提过几次了，没处理成功」）。
 *
 * 根因不是反向 MOVE —— 文件确实搬回去了；是**清单不重画**：
 * `currentBacklog` 以前是纯 getter，组合层读它不订阅任何状态；`restoreUndoneEntries`
 * 把条目并回去时写 `proposed`（普通 var，不可观察）和 `stickyBacklog`（内容相同 ⇒
 * `mutableStateOf` 的结构相等判定直接吞掉通知），于是界面停在「已经搬走」的那一帧。
 *
 * 这里钉住四件事：
 * ① `proposed` 必须是 Compose 状态；
 * ② `currentBacklog` 必须走 `derivedStateOf`（可观察读口）；
 * ③ 撤销成功后仍要把条目并回清单（互联态 / 粘性态 / Room 缓存三处同口径）；
 * ④ 隔离区批量还原则把条目并回 NAS 独有（r763 的链，别回退）。
 */
class NasUndoAndRestoreListTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** task: step3 —— 撤销栈 / 还原回收整块已搬进这个类，函数体锚点跟着换文件。 */
    private fun recoverySource(): String =
        source("com/liangqing/photos/app/NasQuarantineRecoveryActions.kt")

    @Test
    fun `backlog reading must be observable so undo actually redraws the list`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue(
            "proposed 必须是 Compose 状态（普通 var 改了不会通知界面）",
            vm.contains("private var proposed: ProposedSync? by")
        )
        assertTrue(
            "currentBacklog 必须走 derivedStateOf —— 这是「撤销成功但清单没变」的病根",
            vm.contains("val currentBacklog: BacklogReport? by")
        )
        assertFalse(
            "不许退回纯 getter",
            Regex("val currentBacklog: BacklogReport\\?\\s*\\n\\s*get\\(\\)").containsMatchIn(vm)
        )
    }

    @Test
    fun `undo splices the entries back into list state and the room cache`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        // task: step3 —— 函数体搬进 NasQuarantineRecoveryActions，锚点跟着换文件。
        val recovery = recoverySource()
        val block = recovery.substringAfter("suspend fun restoreUndoneEntries()")
            .substringBefore("suspend fun restoreQuarantinedEntries(")
        assertTrue("撤销要把条目并回清单", block.contains("restoringQuarantined(removed)"))
        // task: nas-step0 —— proposed / state / stickyBacklog 的三写已收敛到 updateBacklog。
        // task: step3 —— 回收类不持有宿主，三写通过注入的 landBacklog 落地；这里钉两件事：
        // ①撤销必须走这个唯一写口；②写口本身必须同时写互联态与粘性态。
        assertTrue(
            "互联态与粘性态都要更新（走 updateBacklog 唯一写口）",
            block.contains("landBacklog(restored)")
        )
        val writePoint = vm.substringAfter("private fun updateBacklog(")
            .substringBefore("private fun updateQuarantineCount(")
        assertTrue(
            "写口必须同时更新 proposed 与 stickyBacklog（少一个就是「清单不更新」）",
            writePoint.contains("proposed = ") && writePoint.contains("stickyBacklog = ")
        )
        assertTrue("Room 缓存也要写，否则重进页面又变回搬走的样子", block.contains("saveBacklog("))
        assertTrue(
            "这次再失败的排查线索要落到日志里（用户已连报多次，没有日志只能猜）",
            block.contains("LqQuarantine")
        )
    }

    @Test
    fun `quarantine restore merges into nas-only list`() {
        val recovery = recoverySource()
        val block = recovery.substringAfter("suspend fun restoreQuarantinedEntries(")
            .substringBefore("suspend fun undoNasQuarantine(")
        assertTrue("要按原路径 + 文件名 + 大小拼回身份键", block.contains("Identities.of("))
        assertTrue("并回 NAS 独有清单", block.contains("restoringQuarantinedNas(restored)"))
        assertTrue(
            "字节数拿不到时要按原路径从留底里取回原条目（否则这一项就整条丢了）",
            block.contains("removedByOriginPath[item.originalPath.value]") &&
                recovery.contains("private val removedByOriginPath")
        )
        // task: nas-step0 —— 三写收敛到 updateBacklog，这里钉「界面必须先更新」的那个入口。
        // task: step3 —— 回收类里的入口是注入的 landBacklog（宿主侧就是 updateBacklog）。
        assertTrue("界面必须先更新（stickyBacklog 随 updateBacklog 一起换）", block.contains("landBacklog(merged)"))
        assertTrue("缓存回写放 IO", block.contains("withContext(Dispatchers.IO)"))
    }

    @Test
    fun `viewer stays open on quarantine and advances instead of closing`() {
        // r774（用户拍板）：上滑隔离后应**停在查看器、自动翻下一张**（同手机牌堆），
        // 不再退回宫格；改用 dismissOnTap 闸门解决「点撤销变成关大图」。
        val pages = source("com/liangqing/photos/ui/CollectionPages.kt")
        val block = pages.substringAfter("LaunchedEffect(vm.lastActionOutcome)")
            .substringBefore("pendingQuarantineKeys = emptySet()")
        assertFalse(
            "隔离成功后不再退回宫格（r774 改为停在查看器、列表收缩翻下一张）",
            block.contains("viewing = null")
        )
        assertTrue(
            "撤销胶囊浮层期间必须传 dismissOnTap = !receiptUndoable（否则点撤销会关大图）",
            pages.contains("dismissOnTap = !receiptUndoable")
        )
    }

    @Test
    fun `quarantine screen forwards restored entries to the sync list`() {
        val screen = source("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue(
            "restoredForSync 必须是 LaunchedEffect 的 key —— 它在查手机副本之后才落下，" +
                "只盯 restoredCount 会先跑一次、取到空清单",
            screen.contains("LaunchedEffect(vm.lastActionMessage, vm.restoredCount, vm.restoredForSync)")
        )
        assertTrue(
            "取走即清空（不做二次消费）",
            screen.contains("val pending = vm.takeRestoredForSync()")
        )
        // r780 真机实测：干活必须在页面级 scope 里起 —— effect 里直接 await 会在
        // takeRestoredForSync() 清空 key 的瞬间被取消（合并半路死掉，清单不回来）。
        assertTrue(
            "合并要交给页面级 scope，不能挂在会自取消的 effect 上",
            screen.contains("restoreScope.launch { nasVm.restoreQuarantinedEntries(pending) }")
        )
    }
}
