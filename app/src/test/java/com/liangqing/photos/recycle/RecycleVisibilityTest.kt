package com.liangqing.photos.recycle

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 软删可见性过滤。做错的方向都很隐蔽：
 * 漏一处过滤 → 照片在某个页面"复活"；多过滤一处 → 照片在 App 里彻底看不见。
 */
@RunWith(RobolectricTestRunner::class)
class RecycleVisibilityTest {

    private val context by lazy { ApplicationProvider.getApplicationContext<Context>() }

    private fun image(id: Long, name: String = "IMG_$id.jpg") = ImageFile(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        dateModified = id,
        size = 1000L,
        width = 100,
        height = 100,
        bucketDisplayName = "Camera"
    )

    private val library = (1L..5L).map { image(it) }

    @Test
    fun `回收站里的项从列表隐藏，其余顺序不变`() {
        val recycled = listOf(image(2), image(4))

        val visible = RecycleVisibility.hide(library, RecycleVisibility.keysOf(recycled))

        assertEquals(listOf(1L, 3L, 5L), visible.map { it.id })
    }

    @Test
    fun `回收站为空时原样返回，不做无谓复制`() {
        assertSame(library, RecycleVisibility.hide(library, emptySet()))
    }

    /**
     * r309 用户报障：多选删除 / 大图手势删除后照片仍在宫格里，要到回收站彻底删除、
     * 刷新图库才消失。根因是两条入口都只调外部软删、不碰本页 albumImages，
     * 全靠 LaunchedEffect(allImages) 的间接过滤。这里钉住「拿到选中 keys 立即就地剔除」。
     */
    @Test
    fun `删除回调拿到的选中 keys 立即从相册列表剔除，不依赖重新扫描`() {
        val selectedKeys = listOf(library[1].key, library[3].key).toSet()

        val afterDelete = RecycleVisibility.hide(library, selectedKeys)

        assertEquals(listOf(1L, 3L, 5L), afterDelete.map { it.id })
        // 连点 / 重复回调同一批 keys 不误伤其它项
        assertEquals(afterDelete, RecycleVisibility.hide(afterDelete, selectedKeys))
    }

    @Test
    fun `从回收站移除后照片重新出现（恢复语义）`() {
        val recycled = image(3)
        val beforeRestore = RecycleVisibility.hide(library, RecycleVisibility.keysOf(listOf(recycled)))
        assertEquals(4, beforeRestore.size)

        val afterRestore = RecycleVisibility.hide(library, RecycleVisibility.keysOf(emptyList()))

        assertEquals(5, afterRestore.size)
        assertEquals(library, afterRestore)
    }

    @Test
    fun `匹配按 URI 而不是对象身份，重启后重新加载也能对上`() {
        // 回收站里那条是上一次会话持久化后重新解析出来的对象，与列表里的不是同一个实例。
        val reloadedCopy = image(2, name = "renamed.jpg")

        val visible = RecycleVisibility.hide(library, RecycleVisibility.keysOf(listOf(reloadedCopy)))

        assertEquals(listOf(1L, 3L, 4L, 5L), visible.map { it.id })
    }

    @Test
    fun `同一张图在多个列表里出现时只按 URI 判，不按名字`() {
        val sameUriTwice = listOf(image(2), image(2))

        assertEquals(1, RecycleVisibility.keysOf(sameUriTwice).size)
    }

    // ---------- 相册计数扣减：我最怀疑的就是"相册 ↔ 目录名"这一步对不上 ----------

    private fun album(id: String, path: String?, count: Int) = com.tabula.v3.data.model.Album(
        id = id,
        name = id,
        imageCount = count,
        systemAlbumPath = path
    )

    @Test
    fun `相对路径末段对上目录名就扣减`() {
        val albums = listOf(album("Camera", "DCIM/Camera", 3))
        val recycled = RecycleVisibility.countByBucket(listOf(image(1), image(2)))

        val adjusted = RecycleVisibility.adjustAlbumCounts(albums, recycled)

        // 回收站里两张都属于 Camera（bucketDisplayName 默认 Camera），3 - 2 = 1
        assertEquals(1, adjusted.single().imageCount)
    }

    @Test
    fun `路径带结尾斜杠也要认得`() {
        val albums = listOf(album("Camera", "DCIM/Camera/", 2))

        val adjusted = RecycleVisibility.adjustAlbumCounts(
            albums,
            RecycleVisibility.countByBucket(listOf(image(1)))
        )

        assertEquals(1, adjusted.single().imageCount)
    }

    @Test
    fun `没有系统路径的图集不扣，也不崩`() {
        val albums = listOf(album("自建图集", null, 5))

        val adjusted = RecycleVisibility.adjustAlbumCounts(
            albums,
            RecycleVisibility.countByBucket(listOf(image(1)))
        )

        assertEquals(5, adjusted.single().imageCount)
    }

    @Test
    fun `扣减不会扣成负数`() {
        val albums = listOf(album("Camera", "DCIM/Camera", 1))
        val recycled = RecycleVisibility.countByBucket(listOf(image(1), image(2), image(3)))

        val adjusted = RecycleVisibility.adjustAlbumCounts(albums, recycled)

        assertEquals(0, adjusted.single().imageCount)
    }

    @Test
    fun `回收站为空时原样返回`() {
        val albums = listOf(album("Camera", "DCIM/Camera", 3))

        assertSame(albums, RecycleVisibility.adjustAlbumCounts(albums, emptyMap()))
    }
}
