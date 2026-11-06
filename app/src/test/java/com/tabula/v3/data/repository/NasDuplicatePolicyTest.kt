package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** r252：NAS 侧重复检测 v1。钉住：同大小成组、排序按可释放降序、小文件与唯一项不进。 */
class NasDuplicatePolicyTest {

    private fun e(path: String, size: Long) =
        NasDuplicatePolicy.Entry(path, path.substringAfterLast('/'), size)

    @Test
    fun `同大小成组并按可释放降序`() {
        val groups = NasDuplicatePolicy.groupBySize(
            listOf(
                e("/a/1.mp4", 8L * 1024 * 1024),
                e("/a/2.mp4", 8L * 1024 * 1024),
                e("/b/1.jpg", 3L * 1024 * 1024),
                e("/b/2.jpg", 3L * 1024 * 1024),
                e("/b/3.jpg", 3L * 1024 * 1024),
                e("/c/unique.jpg", 5L * 1024 * 1024)
            )
        )
        assertEquals(2, groups.size)
        // 8MB 对浪费 8MB > 3 张 3MB 组浪费 6MB——降序 8MB 组在前（2 成员）
        assertEquals(8L * 1024 * 1024, groups[0].wastedBytes)
        assertEquals(2, groups[0].members.size)
        assertEquals(6L * 1024 * 1024, groups[1].wastedBytes)
        assertEquals(3, groups[1].members.size)
    }

    @Test
    fun `小于 1 MB 与唯一项不进`() {
        val groups = NasDuplicatePolicy.groupBySize(
            listOf(e("/a/tiny", 500_000L), e("/b/tiny", 500_000L), e("/c/one", 9L * 1024 * 1024))
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `wastedBytes 等于份数减一乘单份`() {
        val g = NasDuplicatePolicy.groupBySize(
            listOf(e("/a/1", 4L * 1024 * 1024), e("/a/2", 4L * 1024 * 1024), e("/a/3", 4L * 1024 * 1024))
        ).single()
        assertEquals(8L * 1024 * 1024, g.wastedBytes)
    }

    @Test
    fun `成员按路径排序稳定展示`() {
        val g = NasDuplicatePolicy.groupBySize(
            listOf(e("/z/1", 2L * 1024 * 1024), e("/a/2", 2L * 1024 * 1024))
        ).single()
        assertEquals(listOf("/a/2", "/z/1"), g.members.map { it.path })
    }
}
