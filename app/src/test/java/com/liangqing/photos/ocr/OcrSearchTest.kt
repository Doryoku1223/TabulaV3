package com.liangqing.photos.ocr

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionSort
import com.tabula.v3.ui.screens.GalleryCell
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
 * r544 建立、r555 扩范围：照片文字搜索。
 *
 * 三件事分开钉：
 * ① 索引范围是「除视频外全部照片」（r555 用户拍板；旧口径「只截图」已作废）；
 * ② 索引库能存能查（SQL LIKE 命中 key）；
 * ③ 搜索谓词把「文件名命中」和「OCR 命中」并起来，且没命中就不多给。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OcrSearchTest {

    // ---- ① 索引范围（r555：全部照片，不再只截图）----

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

    // r676：拼音/首字母与多词 AND。
    @Test
    fun searchSupportsPinyinInitialsAndAndTerms() = runBlocking {
        val repo = OcrIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("py-1", "你好 顺丰快递", 100L)
        repo.save("py-2", "会议纪要", 100L)

        assertTrue("拼音应命中", repo.search(listOf("nihao")).containsKey("py-1"))
        assertTrue("首字母应命中", repo.search(listOf("sfkd")).containsKey("py-1"))
        assertEquals(setOf("py-1"), repo.search(listOf("你好", "顺丰")).keys)
        assertEquals(emptySet<String>(), repo.search(listOf("你好", "会议")).keys)
    }

    // r675：LIKE 通配符必须转义 —— 搜「%」不再把整库都捞回来，但仍能命中真的含 % 的字。
    @Test
    fun searchEscapesLikeWildcards() = runBlocking {
        val repo = OcrIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("wild-1", "折扣 100% 满减", 100L)
        repo.save("wild-2", "普通文本", 100L)

        assertEquals(setOf("wild-1"), repo.keysMatching("100%"))
        val percentHits = repo.keysMatching("%")
        assertTrue(percentHits.contains("wild-1"))
        assertFalse(percentHits.contains("wild-2"))
    }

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

    private fun video(id: Long, name: String) = image(id, name, "DCIM/Camera/").copy(isVideo = true)

    private fun searchOrdered(
        images: List<ImageFile>,
        query: String,
        ocrHits: Set<String>,
        groupPeriod: GalleryGrouping.Period = GalleryGrouping.Period.NONE
    ) = buildAlbumPipeline(
        images = images,
        filter = CollectionFilter(),
        sort = CollectionSort.TIME_NEWEST,
        needsFeatureLookup = false,
        timelineMonth = null,
        groupPeriod = groupPeriod,
        featureLookup = null,
        searchQuery = query,
        ocrHitKeys = ocrHits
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

    // ---- ③b r558：相册内搜索也「文字命中优先」----

    @Test
    fun albumSearchPutsTextHitsBeforeFileNameHits() {
        val byName = image(1, "IMG_20261116_9.jpg", "DCIM/Camera/")
        val byText = image(2, "票据.jpg", "DCIM/Camera/")
        // 两张都进结果（一张文件名命中、一张文字命中），文字命中必须排第一
        val ordered = searchOrdered(
            listOf(byName, byText), "IMG", setOf(byText.key)
        ).sortedImages.map { it.displayName }
        assertEquals(listOf("票据.jpg", "IMG_20261116_9.jpg"), ordered)
    }

    @Test
    fun albumSearchIgnoresGroupingToAvoidDuplicateHeaders() {
        val byName = image(1, "IMG_20261116_9.jpg", "DCIM/Camera/")
        val byText = image(2, "票据.jpg", "DCIM/Camera/")
        // 用户 Dock 里选了「按月」：搜索态必须平铺，否则同一月会被文字命中切成两段、冒出重复组头
        val pipeline = searchOrdered(
            listOf(byName, byText), "IMG", setOf(byText.key), GalleryGrouping.Period.MONTH
        )
        assertEquals(
            "搜索态不应出现任何分组头",
            0,
            pipeline.gridCells.count { it is GalleryCell.Header }
        )
        assertEquals(2, pipeline.sortedImages.size)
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
    fun countsAllPhotosAndSkipsVideosAndIndexed() {
        val images = listOf(
            image(1, "Screenshot_1.png"),
            image(2, "IMG_20261116.jpg", "DCIM/Camera/"),
            video(3, "VID_20261116.mp4")
        )
        assertEquals("分母 = 除视频外的全部照片", 2, OcrIndexer.indexableCount(images))
        assertEquals(
            "已索引的要扣掉",
            1,
            OcrIndexer.pendingCount(images, mapOf(images[0].key to images[0].size))
        )
        assertEquals(
            "全索引完就不能再有待办",
            0,
            OcrIndexer.pendingCount(images, images.associate { it.key to it.size })
        )
        assertEquals("视频不参与", 0, OcrIndexer.pendingCount(listOf(images[2]), emptyMap()))
    }

    // ---- ⑤ r557：索引跟着图库变化自己维护 ----

    @Test
    fun editedPhotoBecomesPendingAgain() {
        val photo = image(1, "IMG_1.jpg")
        // 索引时记的是 100 字节，照片后来被编辑成 200 字节 ⇒ 必须重跑，否则搜到的是旧文字
        assertEquals(0, OcrIndexer.pendingCount(listOf(photo), mapOf(photo.key to 100L)))
        assertEquals(1, OcrIndexer.pendingCount(listOf(photo), mapOf(photo.key to 200L)))
    }

    @Test
    fun pruneDropsOnlyKeysMissingFromLibrary() = runBlocking {
        val repo = OcrIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("k1", "订单号", 10L)
        repo.save("k2", "会议纪要", 10L)
        repo.save("k3", "发票", 10L)

        val removed = repo.pruneMissing(setOf("k1", "k3"))

        assertEquals("只删图库里已经没了的 k2", 1, removed)
        assertEquals(setOf("k1", "k3"), repo.indexedKeys())
        assertEquals("再跑一次没有可删的", 0, repo.pruneMissing(setOf("k1", "k3")))
    }

    @Test
    fun pruneChunksBeyondSqliteVariableLimit() = runBlocking {
        val repo = OcrIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        val total = 1_234
        repeat(total) { repo.save("k$it", "文字", 10L) }

        // 全不在图库里 ⇒ 1200+ 条要分批删（SQLite 绑定变量上限 999，一次 IN 会抛异常）
        assertEquals(total, repo.pruneMissing(emptySet()))
        assertEquals(0, repo.indexedCount())
    }

    @Test
    fun onlyFullLibraryCallerIsAllowedToPrune() {
        // r592：冷启动的后台续跑循环从 MainActivity 搬进了 LocalIndexRunner（进程级），
        // 「传完整图库 ⇒ 开清理」这条准入也随之搬过去 —— 护栏改钉新位置。
        val loopSrc = listOf(
            java.io.File("src/main/java/com/liangqing/photos/index/LocalIndexRunner.kt"),
            java.io.File("app/src/main/java/com/liangqing/photos/index/LocalIndexRunner.kt")
        ).first { it.isFile }.readText()
        assertTrue(
            "后台续跑那份传的是完整图库，必须开清理",
            loopSrc.contains("pruneMissing = true")
        )
        // MainActivity 只负责推池子 + 叫醒循环，不该自己再开一份索引任务
        val mainSrc = listOf(
            java.io.File("src/main/java/com/tabula/v3/MainActivity.kt"),
            java.io.File("app/src/main/java/com/tabula/v3/MainActivity.kt")
        ).first { it.isFile }.readText()
        assertFalse(
            "索引任务必须只有 LocalIndexRunner 一处入口（两处会各开一个 ML Kit 识别器）",
            mainSrc.contains("OcrIndexer.indexPending")
        )

        // 相册页传的是当前相册的子集：一旦带上 pruneMissing，会把别的相册索引全删光
        val albumSrc = listOf(
            java.io.File("src/main/java/com/tabula/v3/ui/screens/AlbumViewScreen.kt"),
            java.io.File("app/src/main/java/com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        ).first { it.isFile }.readText()
        assertFalse("相册页不许清理索引（传的是子集）", albumSrc.contains("pruneMissing"))
    }

    @Test
    fun indexerKeepsIndexingEveryPhotoNotJustScreenshots() {
        // r555 用户拍板：范围从「只截图」扩到全部照片。护栏钉住 —— 谁再把 isScreenshot
        // 这类过滤加回 run() 里，索引就会悄悄退回只覆盖截图，搜索又只能搜到截图。
        val src = listOf(
            java.io.File("src/main/java/com/liangqing/photos/ocr/OcrIndexer.kt"),
            java.io.File("app/src/main/java/com/liangqing/photos/ocr/OcrIndexer.kt")
        ).first { it.isFile }.readText()
        assertFalse(
            "索引范围必须是全部照片，别再引入截图过滤（r555 已拍板扩范围）",
            src.contains("isScreenshot")
        )
    }
}
