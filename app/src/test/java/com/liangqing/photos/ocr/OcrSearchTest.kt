package com.liangqing.photos.ocr

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionSort
import com.tabula.v3.ui.screens.GalleryGrouping
import com.tabula.v3.ui.screens.buildAlbumPipeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r544：截图文字搜索。
 *
 * 三件事分开钉：
 * ① 哪些图算「截图」（判错就会去 OCR 一万张照片）；
 * ② 索引库能存能查（SQL LIKE 命中 key）；
 * ③ 搜索谓词把「文件名命中」和「OCR 命中」并起来，且没命中就不多给。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OcrSearchTest {

    // ---- ① 截图判定 ----

    @Test
    fun screenshotsAreDetectedByFolderOrName() {
        assertTrue(OcrIndexer.isScreenshot("DCIM/Screenshots/", "Screenshot_20261116.png"))
        assertTrue(OcrIndexer.isScreenshot("Pictures/Screenshots/", "whatever.png"))
        assertTrue(OcrIndexer.isScreenshot("Download/", "Screenshot_2026-11-16.png"))
        assertTrue(OcrIndexer.isScreenshot("", "screenshot_1.jpg"))
    }

    @Test
    fun normalPhotosAreNotScreenshots() {
        assertFalse(OcrIndexer.isScreenshot("DCIM/Camera/", "IMG_20261116_120000.jpg"))
        assertFalse(OcrIndexer.isScreenshot("Pictures/WeiXin/", "mmexport1700000000.jpg"))
        assertFalse(OcrIndexer.isScreenshot(null, "MVIMG_20261116.jpg"))
    }

    // ---- ② 索引库 ----

    @Test
    fun indexStoresAndMatchesText() = runBlocking {
        val repo = OcrIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("k1", "订单号 202611160001 顺丰", 100L)
        repo.save("k2", "会议纪要：周五评审", 100L)

        assertEquals(2, repo.indexedCount())
        assertEquals(setOf("k1"), repo.keysMatching("订单号"))
        assertEquals(setOf("k1"), repo.keysMatching("202611160001"))
        assertEquals(setOf("k2"), repo.keysMatching("评审"))
        assertEquals(emptySet<String>(), repo.keysMatching("不存在的词"))
        assertEquals(emptySet<String>(), repo.keysMatching("  "))

        // 空串也要落库：识别不出文字的截图不写会每轮重试，白烧电
        repo.save("k3", "", 100L)
        assertEquals(3, repo.indexedCount())
        assertEquals(3, repo.indexedKeys().size)
    }

    // ---- ③ 搜索谓词 ----

    private fun image(id: Long, name: String, path: String = "DCIM/Screenshots/") = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        dateModified = 1_000L,
        size = 100L,
        width = 10,
        height = 10,
        bucketDisplayName = null,
        relativePath = path,
        dateTaken = null
    )

    private fun search(images: List<ImageFile>, query: String, ocrHits: Set<String>) =
        buildAlbumPipeline(
            images = images,
            filter = CollectionFilter(),
            sort = CollectionSort.TIME_NEWEST,
            needsFeatureLookup = false,
            timelineMonth = null,
            groupPeriod = GalleryGrouping.Period.NONE,
            featureLookup = null,
            searchQuery = query,
            ocrHitKeys = ocrHits
        ).sortedImages.map { it.displayName }.toSet()

    @Test
    fun searchMatchesFileNameOrOcrText() {
        val images = listOf(
            image(1, "Screenshot_20261116_1.png"),
            image(2, "Screenshot_20261116_2.png"),
            image(3, "IMG_2026.jpg")
        )
        // 文件名命中
        assertEquals(setOf("IMG_2026.jpg"), search(images, "IMG_2026", emptySet()))
        // 文件名没命中，但 OCR 命中（key 是 "3@..." 这种 uri 基 key，这里用真实 key 构造）
        val key = images[1].key
        assertEquals(setOf("Screenshot_20261116_2.png"), search(images, "订单号", setOf(key)))
        // 都没命中 ⇒ 空，不硬凑
        assertEquals(emptySet<String>(), search(images, "订单号", emptySet()))
        // 空搜索词 ⇒ 全给（与 r525 同一口径）
        assertEquals(3, search(images, "   ", setOf(key)).size)
    }

    // ---- ④ r551：索引必须真能跑完 ----

    @Test
    fun perProcessBudgetIsLargeEnoughToFinish() {
        // 旧值 40 意味着 5961 张截图要开 149 次 App —— 真机实测只跑到 200 张（3.4%），
        // 等于「搜截图文字」这个功能永远只有零头可用。守住下限，别再退回去。
        assertTrue(
            "每进程预算必须 >= 300（原 40 永远索引不完，见 r550 真机实测）",
            OcrIndexer.DEFAULT_BUDGET >= 300
        )
    }

    @Test
    fun countsOnlyScreenshotsAndSkipsAlreadyIndexed() {
        val images = listOf(
            image(1, "Screenshot_1.png"),                  // 截图（目录命中）
            image(2, "随便什么名字.png"),                    // 截图（目录命中，名字不像也算）
            image(3, "IMG_20261116.jpg", "DCIM/Camera/")   // 普通照片，不算
        )
        assertEquals("分母只数截图", 2, OcrIndexer.screenshotCount(images))
        assertEquals("已索引的要扣掉", 1, OcrIndexer.pendingCount(images, setOf(images[0].key)))
        assertEquals("全索引完就不能再有待办", 0, OcrIndexer.pendingCount(images, images.map { it.key }.toSet()))
        assertEquals("普通照片不参与", 0, OcrIndexer.pendingCount(listOf(images[2]), emptySet()))
    }
}
