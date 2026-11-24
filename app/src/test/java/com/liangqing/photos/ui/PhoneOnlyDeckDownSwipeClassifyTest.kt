package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r765（用户报障③：「手机独有 的牌堆体验和手机本地图片的牌堆的体验没有对齐，比如下滑没法整理到某个图集」）。
 *
 * 病根：手机独有的牌堆就是 NAS 牌堆那一个壳（`NasDeckScreen`），r725 起手机独有在里面已经是
 * `DeckItem.Local`，可这个壳一直写着 `enableDownSwipeClassify = false` + `albums = emptyList()`，
 * 于是同一张手机照片在手机牌堆能下滑归类、在手机独有牌堆下滑只是「保留」。
 *
 * 这里钉住三件事：
 * ① 壳要能接收图集与归类回调，并按**当前卡是不是本机张**逐张开关下滑归类；
 * ② 归类必须走与手机牌堆同一条链（`albumArgs.onAlbumSelect`），不许另起一套复制逻辑；
 * ③ 不许再写死 `enableDownSwipeClassify = false`。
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
    fun `nas deck shell accepts albums and classify callback`() {
        val deck = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue(
            "要有归类回调参数",
            deck.contains("onClassifyLocal: ((com.tabula.v3.data.model.ImageFile, com.tabula.v3.data.model.Album) -> Unit)?")
        )
        assertTrue(
            "要有图集参数",
            deck.contains("albums: List<com.tabula.v3.data.model.Album> = emptyList()")
        )
        assertFalse(
            "不许再写死关闭下滑归类 —— 那就是 r765 的原始 bug",
            Regex("enableDownSwipeClassify\\s*=\\s*false").containsMatchIn(deck)
        )
        assertTrue(
            "开关要跟当前卡走：本机张才归类（NAS 条目没有图集归属）",
            deck.contains("current is DeckItem.Local && onClassifyLocal != null && albums.isNotEmpty()")
        )
        assertTrue(
            "归类面板要真的接到回调上",
            deck.contains("onClassifyToAlbum = { image, album -> onClassifyLocal?.invoke(image, album) }")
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
        assertTrue("图集要与手机牌堆同源（同一份、滤掉隐藏图集）", call.contains("albums = p.albumArgs.albums.filter { !it.isHidden }"))
        assertTrue("要有 onClassifyLocal 的实参", call.contains("onClassifyLocal = { image, album ->"))
    }
}
