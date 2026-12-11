package com.tabula.v3.ui.state

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.MediaLibraryStamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * r960：媒体池状态持有者的行为护栏。
 *
 * 只钉**不需要 MediaStore** 的几条（不起界面、不查询、load() 不跑）：
 * - 初始状态干净（不该一开机就带着上一轮的池子或回收站记账）；
 * - 三份列表在删除类动作里**同进同退**（搬移最容易出现的错就是只摘一份）；
 * - 回收站记账一定带 `deletedAt`（不带就等于"删了又回来了"）；
 * - 还原是补缺不是重复添加，`includeInSorting = false` 时别进待整理池；
 * - `shouldReload` 判完即记（`null` 首次不算变化、变了只报一次）。
 */
@RunWith(RobolectricTestRunner::class)
class MediaPoolControllerTest {

    private lateinit var controller: MediaPoolController

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        controller = MediaPoolController(app.applicationContext)
    }

    private fun image(id: Long, bucket: String = "Camera") = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "$id.jpg",
        dateModified = 0L,
        size = 10L,
        width = 1,
        height = 1,
        bucketDisplayName = bucket
    )

    @Test
    fun `初始状态是干净的`() {
        assertTrue("启动时不该有媒体池", controller.allImages.isEmpty())
        assertTrue(controller.imagesForSorting.isEmpty())
        assertTrue(controller.deletedImages.isEmpty())
        assertTrue(controller.systemBuckets.isEmpty())
        assertTrue("首屏要显示加载态", controller.isLoading)
        assertFalse(controller.videosLoading)
        assertFalse(controller.albumReloadInFlight)
    }

    @Test
    fun `软删记账带时间戳且不动池子`() {
        controller.replacePool(listOf(image(1)), listOf(image(1)), emptyList())

        controller.addToRecycleBin(listOf(image(1)), now = 1234L)

        assertEquals("回收站记账要带上删除时间", 1234L, controller.deletedImages.single().deletedAt)
        assertEquals("软删不动池子（文件还在原处）", 1, controller.allImages.size)
        assertEquals(1, controller.imagesForSorting.size)

        // 再记一次是追加，不是替换
        controller.addToRecycleBin(listOf(image(2)), now = 5678L)
        assertEquals(listOf(1L, 2L), controller.deletedImages.map { it.id })
    }

    @Test
    fun `牌堆上滑要同时摘两份列表并进回收站`() {
        controller.replacePool(listOf(image(1), image(2)), listOf(image(1), image(2)), emptyList())

        controller.removeImage(image(1), now = 99L)

        assertEquals(listOf(2L), controller.allImages.map { it.id })
        assertEquals("待整理池也要摘掉", listOf(2L), controller.imagesForSorting.map { it.id })
        assertEquals(listOf(1L), controller.deletedImages.map { it.id })
        assertEquals(99L, controller.deletedImages.single().deletedAt)
    }

    @Test
    fun `dropKeys 三份一起摘，dropUris 按 uri 摘`() {
        controller.replacePool(
            listOf(image(1), image(2), image(3)),
            listOf(image(1), image(2), image(3)),
            emptyList()
        )
        controller.addToRecycleBin(listOf(image(1), image(2)))

        controller.dropKeys(setOf(image(1).key))

        assertEquals(listOf(2L, 3L), controller.allImages.map { it.id })
        assertEquals("只摘 key=1，待整理池剩 2 和 3", listOf(2L, 3L), controller.imagesForSorting.map { it.id })
        assertEquals(listOf(2L), controller.deletedImages.map { it.id })

        controller.dropUris(setOf(image(3).uri.toString()))

        assertEquals(listOf(2L), controller.allImages.map { it.id })
        assertEquals(listOf(2L), controller.imagesForSorting.map { it.id })
        assertEquals("按 uri 摘不该动回收站记账", listOf(2L), controller.deletedImages.map { it.id })
    }

    @Test
    fun `还原是补缺不重复`() {
        // 池子里还留着 1（软删期间只是被过滤掉）
        controller.replacePool(listOf(image(1)), listOf(image(1)), emptyList())

        controller.restoreToPool(image(1).copy(deletedAt = 777L), includeInSorting = true)

        assertEquals("已有的不要变成两条", 1, controller.allImages.size)
        assertEquals(1, controller.imagesForSorting.size)
        assertEquals("放回池子要清 deletedAt", 0L, controller.allImages.single().deletedAt)

        // 池子里没有的才补进去；且 includeInSorting=false 时不进待整理池
        controller.restoreToPool(image(9).copy(deletedAt = 777L), includeInSorting = false)

        assertEquals(listOf(1L, 9L), controller.allImages.map { it.id })
        assertEquals("图集里的照片不进待整理池", listOf(1L), controller.imagesForSorting.map { it.id })
    }

    @Test
    fun `没有上一次记录时一律不重载`() {
        // 启动那次加载会自己加载一遍，这里再报只会把首屏多刷一遍
        assertFalse(controller.shouldReload(MediaLibraryStamp(10)))
        assertFalse(controller.shouldReload(MediaLibraryStamp(11)))
        assertFalse(controller.shouldReload(null))
    }

    @Test
    fun `shouldReload 判完即记且只报一次`() {
        controller.noteLoadedStamp(MediaLibraryStamp(10))

        // 与记下的相同：不算
        assertFalse(controller.shouldReload(MediaLibraryStamp(10)))
        // 代数变了（新增了照片）：报一次
        assertTrue(controller.shouldReload(MediaLibraryStamp(11)))
        // 报过之后同一个代数不再报（否则每次 resume 都全量重载）
        assertFalse(controller.shouldReload(MediaLibraryStamp(11)))
        // 读失败（null）不算变化，也不会把记下的代数抹掉
        assertFalse(controller.shouldReload(null))
        assertFalse(controller.shouldReload(MediaLibraryStamp(11)))
        // 再变一次照样能报
        assertTrue(controller.shouldReload(MediaLibraryStamp(12)))
    }

    @Test
    fun `replacePool 只换池子不碰回收站`() {
        controller.addToRecycleBin(listOf(image(5)), now = 42L)

        controller.replacePool(listOf(image(1)), listOf(image(2)), emptyList())

        assertEquals(listOf(1L), controller.allImages.map { it.id })
        assertEquals(listOf(2L), controller.imagesForSorting.map { it.id })
        assertEquals("换池子不该顺手清回收站", listOf(5L), controller.deletedImages.map { it.id })
    }
}
