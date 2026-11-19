package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r642：「图库 → NAS 清单 → NAS 重复」清单的构造规则。
 *
 * 两条不能错的地方：
 * 1. **每组留一份** —— 保留份（路径序第一）永远不在清单里，否则「勾选后移隔离」
 *    可能把一组的最后一份也搬走（隔离区虽可放回，但没有任何地方提示过）；
 * 2. 清单条数 = Σ(每组份数 − 1)，与瓦片/设置页右值同一个口径。
 */
class NasDuplicateItemsTest {

    private fun entry(path: String, size: Long = 2L * 1024 * 1024) =
        NasDuplicatePolicy.Entry(
            path = path,
            displayName = path.substringAfterLast('/'),
            sizeBytes = size
        )

    private fun group(vararg paths: String, size: Long = 2L * 1024 * 1024) =
        NasDuplicatePolicy.Group(members = paths.map { entry(it, size) }, sizeBytes = size)

    @Test
    fun keepsTheFirstPathAndListsOnlyTheRedundantCopies() {
        val copies = NasDuplicateItems.redundantCopies(
            listOf(group("/photos/Camera/b.jpg", "/photos/Camera/a.jpg", "/photos/Backup/a.jpg"))
        )

        // 路径序第一份是 /photos/Backup/a.jpg（B < C），它被保留，永远不进清单。
        assertEquals(
            listOf("/photos/Camera/a.jpg", "/photos/Camera/b.jpg"),
            copies.map { it.path }
        )
        assertTrue(copies.all { it.keptPath == "/photos/Backup/a.jpg" })
        assertTrue(copies.all { it.groupSize == 3 })
    }

    @Test
    fun countIsTheSumOfRedundantCopiesNotFiles() {
        val groups = listOf(
            group("/p/a1.jpg", "/p/a2.jpg", "/p/a3.jpg"), // 3 份 → 2 个冗余
            group("/p/b1.jpg", "/p/b2.jpg") // 2 份 → 1 个冗余
        )

        assertEquals(3, NasDuplicateItems.redundantCount(groups))
        assertEquals(3, NasDuplicateItems.redundantCopies(groups).size)
    }

    @Test
    fun singleMemberGroupsNeverAppear() {
        // 防御：策略层已经保证 ≥2 份成组，但快照被改过 / 手拼的组也不能造出“冗余 0 份”的行。
        val single = NasDuplicatePolicy.Group(members = listOf(entry("/p/only.jpg")), sizeBytes = 1024)
        assertEquals(0, NasDuplicateItems.redundantCount(listOf(single)))
        assertTrue(NasDuplicateItems.redundantCopies(listOf(single)).isEmpty())
    }

    @Test
    fun blankPathsAreIgnoredSoAStrayRowCannotBecomeTheKeptCopy() {
        val copies = NasDuplicateItems.redundantCopies(
            listOf(group("/p/b.jpg", "", "/p/a.jpg"))
        )
        assertEquals(listOf("/p/b.jpg"), copies.map { it.path })
        assertEquals("/p/a.jpg", copies.first().keptPath)
    }

    @Test
    fun coverIsTheFirstRedundantCopyAndEmptyWhenNothingToShow() {
        assertEquals(
            "/p/a2.jpg",
            NasDuplicateItems.coverPath(listOf(group("/p/a1.jpg", "/p/a2.jpg")))
        )
        assertEquals(null, NasDuplicateItems.coverPath(emptyList()))
    }
}
