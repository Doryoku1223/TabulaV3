package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r744（用户拍板）：**手机独有本来就是手机上的照片**，大图必须走手机图集那条本地管线。
 *
 * 为什么不是给查看器加平行参数：远端管线只有 `RemoteViewerEntry`，而 HDR/实况标注、
 * 收藏心形、信息面板全都长在本地页（`SwipeableImagePage`）上。要让手机独有也具备，
 * 要么把照片喂成本地 `ImageFile`（本轮做法，零新参数），要么给查看器再加
 * `isFavoriteEntry`/`onToggleFavoriteEntry` 一对参数 —— 后者才是「造第二套轮子」。
 *
 * 这条守卫钉住：手机独有页不得再出现 `remoteItems =`，且本地管线需要的参数一个不少。
 */
class PhoneOnlyViewerPipelineTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** 只截「手机独有」这一个页面函数（NAS 独有 / 大小不同仍在远端管线，不能一起断言）。 */
    private fun phoneOnlyPage(): String {
        val all = source("com/liangqing/photos/ui/CollectionPages.kt")
        val start = all.indexOf("fun PhoneOnlyCollectionScreen(")
        val end = all.indexOf("fun SizeMismatchCollectionScreen(")
        assertTrue("找不到手机独有页函数边界", start >= 0 && end > start)
        return all.substring(start, end)
    }

    @Test
    fun `phone-only viewer uses the local pipeline like the album page`() {
        val page = phoneOnlyPage()
        assertTrue(
            "手机独有必须把 ImageFile 列表喂给本地管线",
            page.contains("items = viewerImages.map { it.asViewerItem() }") && page.contains("viewerPairs")
        )
        assertFalse(
            "手机独有不得再走远端管线（r744 前的写法，导致没有 HDR/实况/收藏）",
            page.contains("remoteItems =")
        )
        assertTrue(
            "r745：回调统一成单套（onDelete / onClassify / onShare），不再有 ImageFile 专属版本",
            page.contains("onDelete =") &&
                page.contains("onClassify =") &&
                page.contains("onShare =") &&
                !page.contains("onDeleteImage") &&
                !page.contains("onClassifyImage")
        )
    }

    @Test
    fun `phone-only viewer exposes hdr motion and favorite like the album page`() {
        val page = phoneOnlyPage()
        assertTrue("HDR 标注要跟随设置开关", page.contains("showHdr = showHdrBadges"))
        assertTrue("实况标注同理", page.contains("showMotionPhoto = showMotionBadges"))
        assertTrue(
            "收藏心形与手机图集同一套偏好（favoriteImageIds）",
            page.contains("isFavorite =") &&
                page.contains("onToggleFavorite =") &&
                page.contains("favoriteImageIds")
        )
    }

    @Test
    fun `activity passes the hdr switch into the phone-only page`() {
        val main = source("com/tabula/v3/MainActivity.kt")
        val start = main.indexOf("com.liangqing.photos.ui.PhoneOnlyCollectionScreen(")
        val end = main.indexOf("val sizeMismatchContent")
        assertTrue("找不到手机独有页调用点", start >= 0 && end > start)
        val call = main.substring(start, end)
        assertTrue("Activity 要把 showHdrBadges 传进去", call.contains("showHdrBadges = showHdrBadges"))
    }
}
