package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: inset-audit —— 信息抽屉（`MediaInfoSheet`）根部**同时**要有导航栏 inset 与宽屏抬升。
 *
 * ## 这条护栏防的是什么（不是「防止没 padding」）
 *
 * 抽屉从 r480 起就有导航栏 inset，写法是 `windowInsetsPadding(WindowInsets.navigationBars)`
 * （与 `navigationBarsPadding()` 语义相同，只是全仓唯一一处另一种拼法）。**所以它不是「没 inset」**。
 * 它缺的是 r914 给同一 overlay 的另外两处底栏（底部动作行、`OcrTextSheet`）做的**宽屏抬升**：
 * `navigationBarsPadding()` 之后再叠 `bottom = LqResponsive.bottomDockBottomPadding()`。
 *
 * 机理（`LqResponsive.bottomDockBottomPadding` 的实测注释，不是推测）：
 * edge-to-edge 窗口的 a11y 根节点取 `appBounds` 高度却从 0 起算，**少算整整一条状态栏** ⇒
 * 屏幕最后「状态栏高」那条带子在无障碍树里被裁掉。720dp 档状态栏 77.3dp，而导航栏只有 ≈24dp，
 * 抽屉底行只离屏底 `nav + 20dp ≈ 44dp` ⇒ 整行（含可点的「复制坐标」行）落进被裁带。
 *
 * 因此后来的人如果觉得"反正有 navigationBarsPadding 了"把 `bottomDockBottomPadding()` 删掉，
 * 720dp 上会**静默回归**（视觉与触摸都正常，只有 a11y 塌），本测试就是钉这一条。
 *
 * 手机档（COMPACT / REGULAR）刻意保持 `0.dp`：抽屉内容底部自有 20dp 内距，
 * 432dp/400dpi 下裁带 ≈46.4dp 只有行内 11dp 下内距的约 2dp 落进去，**文字完整可见**，
 * 不值得为此改动已验收的手机视觉（详见 `docs/TODO.md` P2）。
 */
class MediaInfoSheetWideLiftTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun countOf(s: String, needle: String): Int {
        var i = 0
        var n = 0
        while (true) {
            val k = s.indexOf(needle, i)
            if (k < 0) return n
            n++
            i = k + needle.length
        }
    }

    private fun sheet(): String = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")

    @Test
    fun `sheet root keeps both the nav inset and the wide-screen lift`() {
        val s = sheet()
        assertTrue(
            "根部必须吃导航栏 inset（三键导航时底行不能被系统栏压住）",
            s.contains(".navigationBarsPadding()")
        )
        assertTrue(
            "宽屏抬升不许被删：edge-to-edge 下 a11y 根节点少算一条状态栏，" +
                "720dp 状态栏 77.3dp > 导航栏 24dp ⇒ 底行落进被裁带（视觉正常、只有 a11y 塌）",
            s.contains("LqResponsive.bottomDockBottomPadding()")
        )
    }

    @Test
    fun `the lift is gated on EXPANDED so phones stay pixel-identical`() {
        val s = sheet()
        assertTrue(
            "抬升必须按 LqWidthClass.EXPANDED 分档 —— 无差别加内距会改掉已验收的手机视觉",
            s.contains("LqResponsive.widthClass() == LqWidthClass.EXPANDED")
        )
    }

    @Test
    fun `background is painted before the padding so the lift does not tear the sheet`() {
        val s = sheet()
        val liftVal = s.indexOf("LqResponsive.bottomDockBottomPadding()")
        // r968：抽屉底从字面量换成 LqViewerTone.Sheet（同值），锚点跟着改 —— 断言本身不变。
        val background = s.indexOf(".background(LqViewerTone.Sheet)")
        val nav = s.indexOf(".navigationBarsPadding()")
        val apply = s.indexOf(".padding(bottom = sheetBottomPad)")
        assertTrue("抽屉底色的那一行没找到，锚点失效请更新测试", background >= 0)
        assertTrue("宽屏抬升求值的那一行没找到", liftVal >= 0)
        assertTrue("navigationBarsPadding 的落点没找到", nav >= 0)
        assertTrue("`.padding(bottom = sheetBottomPad)` 的落点没找到", apply >= 0)
        assertTrue(
            "顺序必须是 底色 → 导航栏 inset → 抬升（`padding` 要在 `background` 之后，" +
                "否则抬升会在抽屉底部露出一条实心带、纸面看着被撕开）",
            background < nav && nav < apply
        )
    }

    @Test
    fun `nav inset is applied exactly once`() {
        // 抽屉在 overlay 里是普通 Box 子项，祖先不消费导航栏 inset ⇒ 这里补一次即可；
        // 写两处会变成双倍留白（r914 的 CollectionScreen 覆盖槽之所以能补，是因为那边根 Box 只吃状态栏）。
        assertEquals(
            "抽屉根部只该有一处 navigationBarsPadding()，叠两次会出现双倍底部留白",
            1,
            countOf(sheet(), "navigationBarsPadding()")
        )
    }
}
