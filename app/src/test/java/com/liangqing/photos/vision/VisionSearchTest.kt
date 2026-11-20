package com.liangqing.photos.vision

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.screens.PhotoSearchRanking
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r558：场景/物品搜索。
 *
 * 四件事分开钉：
 * ① 中文查询能展开成英文标签（模型只产出英文，映射表是唯一的翻译层）；
 * ② 标签库能存能查（LIKE 命中）；
 * ③ 清理与「文件变了重跑」的口径；
 * ④ 搜索排序三档：照片文字 > 场景标签 > 文件名。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VisionSearchTest {

    // ---- ① 中文映射 ----

    @Test
    fun chineseQueryExpandsToEnglishLabels() {
        val river = VisionQueryMap.expand("河流")
        assertTrue("「河流」必须能落到 river", river.contains("river"))
        assertTrue("原词也带上（英文用户直接搜时同一条路）", river.contains("河流"))

        val sea = VisionQueryMap.expand("海")
        assertTrue(sea.contains("sea"))
        assertTrue(sea.contains("beach"))
    }

    @Test
    fun englishQueryPassesThrough() {
        assertEquals(listOf("river"), VisionQueryMap.expand("River"))
    }

    @Test
    fun blankQueryExpandsToNothing() {
        assertTrue(VisionQueryMap.expand("   ").isEmpty())
    }

    @Test
    fun unmappedChineseWordIsHonest() {
        // 400 类模型认不出「喷泉」这种细粒度，映射表也不许瞎猜
        assertFalse(VisionQueryMap.knows("喷泉"))
        assertEquals(listOf("喷泉"), VisionQueryMap.expand("喷泉"))
        assertTrue(VisionQueryMap.knows("猫"))
    }

    // ---- ② 标签库 ----

    @Test
    fun libraryStoresTagsAndMatchesTokens() = runBlocking {
        val repo = VisionIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("k1", listOf("River", "Water", "Sky"), 100L)
        repo.save("k2", listOf("Cat", "Furniture"), 100L)

        assertEquals(2, repo.indexedCount())
        assertEquals(setOf("k1"), repo.keysMatching(listOf("river")))
        assertEquals(setOf("k1", "k2"), repo.keysMatching(listOf("river", "cat")))
        assertEquals(setOf("k2"), repo.keysMatching(VisionQueryMap.expand("猫")))
        // 映射不到的词只查它自己，结果为空（不许拿不相干标签凑数）
        assertEquals(emptySet<String>(), repo.keysMatching(VisionQueryMap.expand("喷泉")))
        // 认不出东西的照片也要存一行空标签，否则每轮重试白烧电
        repo.save("k3", emptyList(), 100L)
        assertEquals(3, repo.indexedCount())
        assertEquals(emptyList<String>(), repo.labelsOf("k3"))
    }

    // ---- ③ 维护口径 ----

    // r676：多词 AND（每个词都要在场景标签里命中）。
    @Test
    fun multiTermSearchRequiresAllTerms() = runBlocking {
        val repo = VisionIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("and-1", listOf("zzcat", "zzsofa"), 1L, 0.9)
        repo.save("and-2", listOf("zzcat"), 1L, 0.8)

        assertEquals(
            setOf("and-1"),
            repo.search(listOf(listOf("zzcat"), listOf("zzsofa"))).keys
        )
    }

    // r675：标签要按 | 边界命中 —— 以前 car 会连带命中 cardboard。
    @Test
    fun tokenMatchRequiresLabelBoundary() = runBlocking {
        val repo = VisionIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("bound-1", listOf("zzcardboard"), 1L)
        repo.save("bound-2", listOf("zzcar", "road"), 1L)

        assertEquals(setOf("bound-2"), repo.keysMatching(listOf("zzcar")))
    }

    @Test
    fun pendingCountsSizeChangeAsPending() {
        val photo = image(1, "IMG_1.jpg")
        assertEquals(0, VisionIndexer.pendingCount(listOf(photo), mapOf(photo.key to 100L)))
        assertEquals(1, VisionIndexer.pendingCount(listOf(photo), mapOf(photo.key to 200L)))
        assertEquals("一张照片算一张可识别", 1, VisionIndexer.indexableCount(listOf(photo)))
        val video = photo.copy(isVideo = true)
        assertEquals("视频不参与场景识别", 0, VisionIndexer.indexableCount(listOf(video)))
    }

    @Test
    fun pruneDropsOnlyMissingKeys() = runBlocking {
        val repo = VisionIndexRepository.forTest(ApplicationProvider.getApplicationContext())
        repo.save("k1", listOf("River"), 10L)
        repo.save("k2", listOf("Cat"), 10L)
        repo.save("k3", listOf("Sky"), 10L)

        assertEquals(1, repo.pruneMissing(setOf("k1", "k3")))
        assertEquals(setOf("k1", "k3"), repo.keysMatching(listOf("river", "sky")))
        assertEquals(0, repo.pruneMissing(setOf("k1", "k3")))
    }

    // ---- ④ 排序三档 ----

    private fun image(id: Long, name: String, time: Long = 1_000L) = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        dateModified = time,
        size = 100L,
        width = 10,
        height = 10,
        bucketDisplayName = "Camera",
        relativePath = "DCIM/Camera/",
        dateTaken = time
    )

    @Test
    fun labelHitBeatsFileNameHit() {
        val byName = image(1, "IMG_2026.jpg", time = 9_000L)
        val byLabel = image(2, "海.jpg", time = 1_000L)

        val ranked = PhotoSearchRanking.rank(
            listOf(byName, byLabel), "IMG", emptySet(), setOf(byLabel.key)
        )
        assertEquals(listOf("海.jpg", "IMG_2026.jpg"), ranked.map { it.displayName })
    }

    @Test
    fun textHitBeatsLabelHit() {
        val byLabel = image(1, "河.jpg", time = 9_000L)
        val byText = image(2, "票据.jpg", time = 1_000L)

        val ranked = PhotoSearchRanking.rank(
            listOf(byLabel, byText), "河", setOf(byText.key), setOf(byLabel.key)
        )
        assertEquals("照片文字命中优先于场景标签", listOf("票据.jpg", "河.jpg"), ranked.map { it.displayName })
    }
}
