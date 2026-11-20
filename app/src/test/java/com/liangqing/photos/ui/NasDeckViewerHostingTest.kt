package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r662 用户报障：NAS 文件夹范围下从牌堆打开大图，查看器顶部露出牌堆背景与控件。
 *
 * 根因：r660 把 NAS 页塞进 `DeckScreen` 里 `TopBar` 之下的 `weight(1f)` 槽，
 * 查看器 overlay 只能覆盖槽位剩余高度 ⇒ 顶栏与状态栏永远露在外面。
 *
 * 判据（源码级，与 r487 幽灵条目护栏同一写法）：
 * 1. 顶栏必须以槽位形式进 NAS 页 —— overlay 才有机会把它盖住；
 * 2. overlay 必须画在卡片区（最后一个 weight(1f)）之后、页面的整屏层；
 * 3. 外层 `DeckScreen` 必须整屏交给 NAS 页，且不再出现 topBar 下的 weight 槽。
 */
class NasDeckViewerHostingTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String = File(sourceRoot(), path).readText()

    @Test
    fun `nas deck owns the top bar slot and the viewer sits after the content`() {
        val nas = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue("NAS 牌堆必须接收顶栏槽位（顶栏在本页内画，查看器才盖得住）",
            nas.contains("topBar: @Composable () -> Unit"))

        val topBarCall = nas.indexOf("topBar()")
        val overlay = nas.indexOf("SwipeableViewerOverlay(")
        val lastWeight = nas.lastIndexOf("weight(1f)")
        assertTrue("顶栏槽位必须真的画出来", topBarCall >= 0)
        assertTrue("查看器必须出现在顶栏槽位之后", overlay > topBarCall)
        assertTrue("查看器必须画在卡片区之后（整屏层，不能困在 weight 槽里）",
            lastWeight in 0 until overlay)
        assertFalse("顶栏槽位只允许一个调用点：movableContentOf 在 AnimatedContent 过渡期会崩" +
            "（r662 实测 already has a parent）", nas.contains("movableContentOf"))
    }

    @Test
    fun `deck screen hands the whole screen to the nas deck`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        val idx = deck.indexOf("com.liangqing.photos.ui.NasDeckScreen(")
        assertTrue("找不到 NAS 页调用点", idx >= 0)
        val call = deck.substring(idx, minOf(deck.length, idx + 2500))

        assertTrue("顶栏必须以槽位传入 NAS 页", call.contains("topBar = {"))
        assertTrue("必须把整屏交给 NAS 页（状态栏/导航栏内边距在页内自己加）",
            call.contains("Modifier.fillMaxSize()"))
        assertFalse("NAS 页不能再塞进顶栏下面的 weight 槽（查看器会露顶）",
            call.contains("Modifier.weight(1f)"))
    }
}
