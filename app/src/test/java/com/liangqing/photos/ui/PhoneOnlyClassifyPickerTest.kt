package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r743（用户报障）：手机独有的大图「下滑 → 归类到图集」弹层，必须与手机图集**同一个组件、
 * 同一份数据**。
 *
 * 病根：两处都调 `AlbumPickerDialog`，但手机独有传的是 `allImages = emptyList()`，
 * 而弹窗是按 `album.coverImageId` 从池子里找封面的 —— 于是每一行退化成「色块 + emoji」，
 * 手机图集那边却是真实照片缩略图。同一个组件、两个观感。
 *
 * 这里钉住两件事，防止有人再把空池子写回去：
 * ① 手机独有的弹窗必须用 `albumCoverPool`（由 Activity 传 `visibleImages`）；
 * ② 手机独有页面源码里不得再出现 `allImages = emptyList()`。
 */
class PhoneOnlyClassifyPickerTest {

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
    fun `phone-only classify picker uses the same cover pool as the album page`() {
        val pages = source("com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue(
            "手机独有必须把 albumCoverPool 交给 AlbumPickerDialog（否则弹窗没有封面）",
            // r813：封面池现在要在调用点转成 ImmutableList（弹窗入口吃不可变集合），
            // 判据跟着改成"喂的就是 albumCoverPool"，避免钉死写法后又挡不住真回退。
            pages.contains("allImages = remember(albumCoverPool) { albumCoverPool.toImmutableList() }")
        )
        assertFalse(
            "不许再把空图池写死进弹窗 —— 那就是 r743 的原始 bug",
            pages.contains("allImages = emptyList()")
        )
        assertTrue(
            "albumCoverPool 要有明确的默认值，调用方漏传时不至于编译不过",
            pages.contains("albumCoverPool: List<com.tabula.v3.data.model.ImageFile> = emptyList()")
        )
    }

    @Test
    fun `activity feeds the picker with the same visible image pool as the album page`() {
        val main = source("com/tabula/v3/MainActivity.kt")
        // 手机图集：allImages = mediaForAlbums；手机独有必须同源。
        assertTrue("手机图集用 mediaForAlbums 当封面池", main.contains("allImages = mediaForAlbums"))
        assertTrue(
            "手机独有也要用 mediaForAlbums（同一份 visibleImages），别再另起一份",
            main.contains("albumCoverPool = mediaForAlbums")
        )
    }
}
