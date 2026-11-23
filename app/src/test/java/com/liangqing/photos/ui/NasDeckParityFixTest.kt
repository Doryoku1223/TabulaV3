package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r748（用户报障三连）护栏：
 * 1. NAS 牌堆撤销后，卡片要插回、完成页「X 张删除」要回退；
 * 2. 远端缩略图缓存要有版本（旧横图不能继续命中），原图级也要按 EXIF 校正；
 * 3. NAS 牌堆里的手机本机张，大图底部要有分享 / 收藏（与手机牌堆同款）。
 */
class NasDeckParityFixTest {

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
    fun `nas deck undo restores card and decrements completion count`() {
        val s = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue(
            "要记住最近一次隔离的卡片（含原位置）",
            s.contains("lastNasDisposed") && s.contains("media to restoreIndex")
        )
        assertTrue(
            "撤销成功后必须调用 onRestoreNasItem —— 它同时插回卡片并回退 nasBatchReviewed",
            s.contains("lastNasDisposed?.let { (media, restoreIndex) ->") &&
                s.contains("onRestoreNasItem(media, restoreIndex)")
        )
        assertFalse(
            "不许只调 vm.undoNasQuarantine() 就完事（那是「撤销了但还显示已删除」的原始 bug）",
            Regex("val ok = vm\\.undoNasQuarantine\\(\\)[\\s\\S]{0,260}?message = if \\(ok\\)")
                .containsMatchIn(s)
        )
    }

    @Test
    fun `remote thumbnail cache is versioned and originals get exif correction`() {
        val cache = source("com/liangqing/photos/cache/NasThumbDiskCache.kt")
        assertTrue(
            "缓存键要带版本，旧版横图不能继续命中",
            cache.contains("CACHE_V") && cache.contains("v\$CACHE_V|")
        )
        val thumbs = source("com/liangqing/photos/ui/QuarantineThumbs.kt")
        assertTrue(
            "原图级解码后要过 EXIF 校正（否则替换掉已修正的缩略图）",
            thumbs.contains("internal suspend fun loadOriginalBitmap") &&
                thumbs.contains("applyExifOrientation(bytes, decoded)")
        )
    }

    @Test
    fun `phone-local cards in nas deck get share and favorite in viewer`() {
        val s = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue("要有分享回调", s.contains("onShare = { item ->"))
        assertTrue(
            "收藏走同一份 AppPreferences（与手机牌堆同源）",
            s.contains("isFavorite = { item ->") &&
                s.contains("onToggleFavorite = { item ->") &&
                s.contains("favoriteImageIds")
        )
        assertTrue(
            "只对本地行生效（远端项仍由查看器挡掉，不能瞎猜收藏键）",
            s.contains("item.imageOrNull?.id?.toString() in favoriteIds")
        )
    }
}
