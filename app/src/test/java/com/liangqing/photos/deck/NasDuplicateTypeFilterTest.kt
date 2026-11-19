package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r650 护栏：「NAS 重复」页的类型筛选必须在**组内**过滤，且过滤后不足 2 份的组要整组隐藏。
 *
 * 用户报障原话：「nas 重复这个相册的浏览器也要有筛选功能」。
 * 这一页按「同字节」分组、一组一张卡；如果只筛掉组员却留着空壳卡，用户会看到
 * 一行成员、按了没东西可清的卡 —— 所以低于 2 份必须整组消失。
 */
class NasDuplicateTypeFilterTest {

    private fun entry(name: String, size: Long = 1024L * 1024L) =
        NasDuplicatePolicy.Entry(path = "/nas/$name", displayName = name, sizeBytes = size)

    private fun group(vararg names: String, size: Long = 1024L * 1024L) =
        NasDuplicatePolicy.Group(
            members = names.map { entry(it, size) },
            sizeBytes = size
        )

    @Test
    fun `全部筛选原样返回`() {
        val groups = listOf(group("a.jpg", "b.jpg"), group("c.mp4", "d.mp4", size = 2L * 1024 * 1024))
        val out = NasDuplicateTypeFiltering.apply(groups, NasDuplicateTypeFilter.ALL)
        assertEquals(2, out.size)
        assertEquals(2, out[0].members.size)
        assertEquals(2, out[1].members.size)
    }

    @Test
    fun `图片筛选只留图片且不足两份的组整组消失`() {
        // 第 1 组：图 + 视频混排 ⇒ 筛图片后只剩 1 份 ⇒ 整组隐藏
        // 第 2 组：两张图 ⇒ 保留
        // 第 3 组：两张视频 ⇒ 筛图片后为空 ⇒ 隐藏
        val groups = listOf(
            group("a.jpg", "b.mp4"),
            group("c.jpg", "d.jpeg", size = 3L * 1024 * 1024),
            group("e.mp4", "f.mov", size = 4L * 1024 * 1024)
        )
        val out = NasDuplicateTypeFiltering.apply(groups, NasDuplicateTypeFilter.IMAGE)
        assertEquals(1, out.size)
        assertEquals(3L * 1024 * 1024, out[0].sizeBytes)
        assertTrue(out[0].members.all { !it.displayName.endsWith(".mp4") })
    }

    @Test
    fun `视频筛选保留视频并重算可释放字节`() {
        val groups = listOf(
            group("a.jpg", "b.mp4", size = 5L * 1024 * 1024),
            group("c.mp4", "d.mov", "e.MP4", size = 6L * 1024 * 1024)
        )
        val out = NasDuplicateTypeFiltering.apply(groups, NasDuplicateTypeFilter.VIDEO)
        assertEquals(1, out.size)
        assertEquals(3, out[0].members.size)
        // 3 份留 1 份 ⇒ 可释放 2 × size
        assertEquals(2 * 6L * 1024 * 1024, NasDuplicateTypeFiltering.releasableBytes(out))
        // 冗余副本数 = 组员数 - 1
        assertEquals(2, NasDuplicateTypeFiltering.redundantCount(out))
    }

    @Test
    fun `扩展名大小写与无扩展名都不炸`() {
        val groups = listOf(group("A.JPG", "B.JPG"), group("noext", "noext2", size = 7L * 1024))
        val images = NasDuplicateTypeFiltering.apply(groups, NasDuplicateTypeFilter.IMAGE)
        // 两张 .JPG 大写扩展名要算图片；无扩展名不算视频、按图片处理
        assertEquals(2, images.size)
    }
}
