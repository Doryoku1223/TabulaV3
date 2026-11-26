package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r764（用户报障）：手机独有的**宫格**没有 HDR 标注，同一张照片在大图里有、在宫格里没有，
 * 与手机图集两种观感。
 *
 * 修法不是"再写一遍 HDR 判定"，而是让宫格走手机图集那条**同一个检测 + 同一份缓存**
 * （`rememberHdrBadge`），只多两条约束：
 * ① 并发上限（一次最多 3 张在读文件头，避免一屏格子同时 openInputStream）；
 * ② 只问 HDR（实况结论手机独有的深扫缓存已有，不必再扫文件尾那 512KB）。
 *
 * 这组守卫钉住：探针只从手机侧清单来、只走共享件、且不许退化成"自己读 EXIF"。
 */
class PhoneOnlyGridHdrTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun slice(text: String, from: String, to: String): String {
        val start = text.indexOf(from)
        // 结束标记必须从起点之后找：文件里第一个 ')' 在定义之前也有一堆。
        val end = if (to.isEmpty()) text.length else text.indexOf(to, start + from.length)
        assertTrue("找不到边界：$from / $to", start >= 0 && end > start)
        return text.substring(start, end)
    }

    private fun phoneOnlyPage(): String =
        slice(
            source("com/liangqing/photos/ui/CollectionPages.kt"),
            "fun PhoneOnlyCollectionScreen(",
            "fun SizeMismatchCollectionScreen("
        )

    @Test
    fun `phone-only entries carry an hdr probe for photos`() {
        val page = phoneOnlyPage()
        assertTrue(
            "手机独有必须给照片挂 hdrProbe（视频不判，与相册页同一取舍）",
            page.contains("hdrProbe = if (item.mediaType == MediaType.IMAGE)")
        )
        assertTrue(
            "探针要复用同一条 URI→ImageFile 转换，不许另写一套解析",
            page.contains("item.toRecycleImageFile()?.let { HdrProbe(")
        )
        // 开关不在页面上传递：共用浏览器的形参列表带 lint baseline 条目，动签名会把 baseline 顶掉。
        assertFalse(
            "手机独有页不再往 CollectionScreen 传 HDR 开关参数（开关在浏览器里读偏好）",
            page.contains("showHdrBadges = showHdrBadges")
        )
    }

    @Test
    fun `collection shell forwards the probe without changing browser signature`() {
        val shell = source("com/liangqing/photos/ui/CollectionScreen.kt")
        // r861（P1-01）：两处 BrowserItem 构造连同 shown/分组逻辑搬进了 CollectionDerived.build，
        // 断言跟着搬 —— 否则 substringAfter 找不到锚点会静默返回空串，护栏变成假绿/假红。
        val derived = source("com/liangqing/photos/ui/CollectionDerived.kt")
        assertTrue(
            "BrowserItem 构造必须带上 HDR 探针（平铺与分组共用同一个 toBrowserItem）",
            derived.contains("hdrProbe = hdrProbe")
        )
        assertTrue(
            "平铺与分组两个分支都要走同一个构造，不许各写一份",
            Regex("toBrowserItem\\(").findAll(derived).count() >= 2
        )
        assertFalse(
            "MediaBrowser 调用点不得加 HDR 形参（会顶掉既有 lint baseline）",
            shell.contains("showHdrBadges = showHdrBadges")
        )
        // 探针只允许基础类型：ImageFile/Uri 进来会让 @Immutable 的 CollectionEntry 退化。
        val probeClass = slice(shell, "data class HdrProbe(", ")")
        assertTrue("探针要有 MediaStore id", probeClass.contains("val id: Long"))
        assertTrue("探针要有 content URI 字符串", probeClass.contains("val uri: String"))
        assertFalse("探针不许放 Android 类型", probeClass.contains("Uri"))
        assertFalse(
            "CollectionEntry 的探针字段只许是 HdrProbe?，不许直接放 ImageFile",
            shell.contains("val hdrProbe: ImageFile")
        )
    }

    @Test
    fun `grid badge reuses the shared detector instead of a private exif read`() {
        val browser = source("com/liangqing/photos/ui/MediaBrowser.kt")
        assertTrue(
            "宫格 HDR 必须走共享件 rememberHdrBadge（与手机图集同一检测、同一缓存）",
            browser.contains("rememberHdrBadge(")
        )
        assertFalse(
            "宫格不许自己开文件读 EXIF —— 那就是又造一套判定",
            browser.contains("ExifInterface") || browser.contains("ImageFeatureDetector")
        )
        assertTrue(
            "HDR 文字签要并进同一排角标（与相册页同位置同款式）",
            browser.contains("item.badges + \"HDR\"")
        )
        assertTrue(
            "开关读全 App 同一个偏好（手机图集/牌堆/回收站都读它）",
            browser.contains("rememberAppPreferences().showHdrBadges")
        )
        assertTrue(
            "探针从 BrowserItem 来，探针为空（NAS 侧）一律不判",
            browser.contains("val probe = item.hdrProbe")
        )
    }

    @Test
    fun `shared badge has a concurrency cap and only asks for hdr`() {
        val state = source("com/tabula/v3/ui/util/ImageFeatureState.kt")
        assertTrue("并发闸门要真的存在", state.contains("Semaphore(GRID_PROBE_SLOTS)"))
        assertTrue("闸门上限不许被改成无限制", state.contains("GRID_PROBE_SLOTS = 3"))
        // 边界不写死行尾字符：这个文件是 CRLF，写 '\n' 会永远匹配不上。
        val badge = slice(state, "fun rememberHdrBadge(", "预加载图片特征")
        assertTrue("只问 HDR，不重复做实况探测", badge.contains("checkMotion = false"))
        assertTrue("必须复用既有缓存，角标才会立刻跟上手机图集", badge.contains("ImageFeatureCache.put"))
    }
}
