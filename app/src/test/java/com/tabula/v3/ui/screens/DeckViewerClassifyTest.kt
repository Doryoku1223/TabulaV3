package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r746（用户实锤）：手机牌堆的**下滑**语义必须两处一致。
 *
 * 卡片下滑一直是「归类到图集」（`CardStack` 的 DOWN = 归类，走 `onClassifyToAlbum` /
 * `onDownSwipeTrigger`）；但 r733 换共用查看器后，大图里的下滑被做成了「保留（markSeen）」，
 * 而提示条仍然写着「松手选择图集归类」—— 动作和提示对不上，用户一眼就看出来了。
 *
 * 现在大图下滑复用卡片那条链路（同一个 `AlbumSelectionSheet` + 归类 + 撤销回执 + 批次摘项）。
 * 这条守卫钉住：大图里不许再把下滑接回 `onKeep`。
 */
class DeckViewerClassifyTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** task: i18n-cleanup —— 文案已进资源，锚点要连资源一起看。 */
    private fun resourceText(path: String): String {
        val f = listOf(File("src/main/res/$path"), File("app/src/main/res/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到资源文件 $path")
        return f.readText()
    }

    /** 只看大图那一段（从 viewerState 展开到撤销条之前），避免误伤卡片与其它 onKeep 调用。 */
    private fun viewerBlock(): String {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        val start = deck.indexOf("local.viewerState?.let { state ->")
        val end = deck.indexOf("// 撤销 Snackbar（支持归档撤销和删除撤销）")
        assertTrue("找不到牌堆大图块边界", start >= 0 && end > start)
        return deck.substring(start, end)
    }

    @Test
    fun `deck viewer down swipe classifies into an album like the card`() {
        val viewer = viewerBlock()
        assertTrue(
            "下滑必须接 onClassify（与卡片下滑同一语义）",
            viewer.contains("onClassify =")
        )
        assertFalse(
            "下滑不许再接回「保留（onKeep）」—— 那正是 r746 报的不一致",
            viewer.contains("onKeep =")
        )
        assertTrue(
            "归类要复用牌堆已有的图集选择弹层，不另写一套",
            viewer.contains("local.showAlbumSelectionSheet = true")
        )
        assertTrue(
            "批次摘项后 viewerState 是静态快照，必须先关大图再弹层",
            viewer.contains("local.viewerState = null")
        )
    }

    @Test
    fun `local swipe hint still says classify so hint and action agree`() {
        val hints = source("com/tabula/v3/ui/components/ViewerSwipeHints.kt")
        assertTrue(
            "本机页下滑提示要写「归类」，与大图实际动作一致",
            hints.contains("downText = context.getString(R.string.vsh_local_down)")
        )
        assertTrue(
            "「归类」两个字必须落在中文资源里",
            resourceText("values/strings_i18n_tail3.xml")
                .contains("<string name=\"vsh_local_down\">松手选择图集归类</string>")
        )
    }
}
