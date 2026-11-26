package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 手机独有牌堆的「下滑归类」必须与手机牌堆**整套**一致。
 *
 * 病史：
 * - r765 只把一个回调接上了（`onClassifyLocal`），归类模式在 `SwipeableCardStack` 内部生效，
 *   可图集标签条（`DeckTagModeArea`/`AlbumDropTarget`）是**手机牌堆页面**画的东西 ——
 *   手机独有牌堆页没有它。于是下滑进了归类模式，屏幕上却看不到任何图集；
 *   松手还会按 `albums[0]`（`fallbackTarget`，因为 `tagPositions` 是空表）**静默归到第一个图集**。
 * - 同一轮里还有第二个缺口：归类成功后只「入队」，不摘项、不给回执 —— 卡片原地不动，
 *   用户看到的就是「下滑了没反应」（r776 用户复测原话）。
 *
 * 现在钉住四件事：
 * ① 本页要真的画出标签条（`DeckTagModeArea`），而不是只有开关；
 * ② 开关与标签条用**同一个**判据（`canClassifyHere`），不许两处各算一遍；
 * ③ 归类后必须摘项 + 给「已添加到「X」」回执（回执超时才提交归档 = 延迟提交，撤销零风险）；
 * ④ 归类 = 复制，所以本页必须有「清理原图」入口（同一个回调）；
 * ⑤ 不许再写死 `enableDownSwipeClassify = false`。
 */
class PhoneOnlyDeckDownSwipeClassifyTest {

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
    fun `nas deck shell draws the same tag bar as the phone deck`() {
        val deck = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue(
            "本页要真的画图集标签条（DeckTagModeArea），否则下滑归类没有可选目标",
            deck.contains("com.tabula.v3.ui.screens.DeckTagModeArea(")
        )
        assertTrue(
            "标签条必须走 SWIPE_AUTO（与手机牌堆同一个模式）",
            deck.contains("com.tabula.v3.data.preferences.TagSelectionMode.SWIPE_AUTO")
        )
        assertTrue(
            "开关与标签条必须同一判据（canClassifyHere），否则会出现「开关开了但没标签条」",
            deck.contains("enableDownSwipeClassify = canClassifyHere")
        )
        assertTrue(
            "判据要跟当前卡走：本机张才归类（NAS 条目没有图集归属）",
            deck.contains("val canClassifyHere = current is DeckItem.Local &&")
        )
        assertFalse(
            "不许再写死关闭下滑归类 —— 那就是 r765 的原始 bug",
            Regex("enableDownSwipeClassify\\s*=\\s*false").containsMatchIn(deck)
        )
    }

    @Test
    fun `classify removes the card and shows an undoable receipt`() {
        val deck = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue("归类后要把这张从本批摘掉", deck.contains("classifyArgs.onRemoveClassified?.invoke(image)"))
        // r877：回执文案迁资源、类型改成枚举 ⇒ 断言钉"资源键 + 可撤销类型"，比原来的文案匹配更强。
        assertTrue("要有归类回执文案", deck.contains("R.string.deck_added_to_album"))
        assertTrue(
            "归类回执必须标成可撤销类型（撤销窗口靠它，不再靠文案前缀）",
            deck.contains("receiptKind = NasReceiptKind.CLASSIFIED")
        )
        assertTrue(
            "回执超时 = 确认归档（延迟提交语义，与手机牌堆 onDismiss 同款）",
            deck.contains("classifyArgs.onCommitQueue?.invoke()")
        )
        assertTrue("撤销 = 取消排队 + 卡片插回", deck.contains("classifyArgs.onUndoQueue?.invoke()"))
        // r877：时长判定搬进 NasReceiptPolicy，"4s > 3s" 那条由 NasReceiptPolicyTest 直接钉住；
        // 这里只要求本页**委托**给策略，别又写回字面量。
        assertTrue(
            "归类回执的停留时间必须走策略（4s > 胶囊 3s，见 NasReceiptPolicyTest）",
            deck.contains("NasReceiptPolicy.dwellMs(receiptKind)")
        )
    }

    @Test
    fun `deck screen wires the phone-only deck to the same classify chain as the phone deck`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        val call = deck.substringAfter("com.liangqing.photos.ui.NasDeckScreen(")
            .substringBefore("else -> {")
        assertTrue(
            "手机独有牌堆要接手机牌堆同一条归类链（albumArgs.onAlbumSelect）",
            call.contains("p.albumArgs.onAlbumSelect(image.id, image.uri.toString(), album.id)")
        )
        assertTrue(
            "图集要与手机牌堆同源（同一份、滤掉隐藏图集）",
            call.contains("albums = p.albumArgs.albums.filter { !it.isHidden }")
        )
        assertTrue("要有 classifyArgs 的实参", call.contains("classifyArgs = com.liangqing.photos.ui.NasDeckClassifyArgs("))
        assertTrue("撤销/提交要走 albumArgs 同一条链", call.contains("onUndoQueue = { p.albumArgs.onUndoAlbumAction() }"))
    }

    /**
     * r778（用户报障「底部会多一行『N 张原图待清理 · 点此清理』，这个删掉，不好看」）：
     * 牌堆底部**不许**再出现那行文字入口；清理原图只留在手机图库顶栏那枚图标上。
     */
    @Test
    fun `nas deck must not show the cleanup text entry again`() {
        val deck = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertFalse(
            "牌堆底部不许再有「N 张原图待清理」那行字",
            deck.contains("张原图待清理")
        )
        assertFalse(
            "不许再引入 CleanupSourceEntry",
            deck.contains("CleanupSourceEntry")
        )
    }
}
