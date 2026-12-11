package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r883：钉住「完成页的出口回调真的被接线」。
 *
 * ## 为什么要有这条
 * 真机 P0：完成页新增的「回到图库」点了没反应 —— 按钮本身可点（`clickable=true`），
 * 但 `DeckScreen` 的 `onNavigateToAlbums` 参数**从来没被 MainActivity 传过**，默认值是 `{}`。
 * 按钮在、回调空，点下去什么也不发生，而且**没有任何测试会红**。
 *
 * 这和 r778 的 `onRestartBatch` 是同一类事故（"按钮能点，什么都不发生"）。
 * 这类 bug 的共同特征是：**参数有默认空 lambda + 调用点漏传**，所以护栏要钉"调用点传了"，
 * 而不是钉"参数存在"。
 */
class DeckCompletionExitWiringTest {

    private fun source(rel: String): String {
        val f = listOf(File("src/main/java/$rel"), File("app/src/main/java/$rel"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到源码 $rel")
        return f.readText()
    }

    @Test
    fun `back to library is wired in MainActivity`() {
        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue(
            "「回到图库」的回调必须在 MainActivity 里真的传进去，否则按钮点了没反应（r880 的 P0）",
            main.contains("onNavigateToAlbums = {")
        )
        // 语义也钉住：回图库 = 切到 DECK 的图库 tab（与 NAS 同步页的 onOpenGallery 一致），
        // 不要写成"跳某个新 screen"。
        // r959：图集会话状态搬进 `AlbumSessionController`（`gallery`），语义不变——
        // 「回图库」仍然是切图库态，不是换 screen。
        assertTrue(
            "回图库应当是切图库态，不是换 currentScreen",
            main.contains("onNavigateToAlbums = { gallery.enterAlbumMode() }")
        )
    }

    @Test
    fun `completion screen offers the exit and DeckScreen passes it`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue("完成页要把 onOpenLibrary 传给 BatchCompletionScreen",
            deck.contains("onOpenLibrary = p.onNavigateToAlbums"))
        val completion = source("com/tabula/v3/ui/components/BatchCompletionScreen.kt")
        assertTrue("完成页必须有这个可选出口参数", completion.contains("onOpenLibrary"))
        assertTrue("出口按钮要真的渲染", completion.contains("R.string.deck_back_to_library"))
    }
}
