package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 忽略名单：历史累积里必然有一批"我就是要留着"的差异。
 * 没有它，4380 项只能一页页翻，而且每次重扫都要从头再看一遍。
 */
class BacklogIgnoreTest {

    private fun observed(nas: List<String>, phone: List<String>) = Fixtures.observed(
        nasPathsByIdentity = Fixtures.nasPaths(nas),
        phoneEntries = phone.map { Fixtures.phone(it) }
    )

    @Test
    fun ignoredNasOnlyDisappearsFromTheList() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        assertEquals(1, full.nasOnly.size)

        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )
        assertTrue("被忽略的身份不再列出", filtered.nasOnly.isEmpty())
    }

    @Test
    fun ignoredPhoneOnlyDisappearsFromTheList() {
        val observed = observed(nas = listOf("a.jpg"), phone = listOf("a.jpg", "b.jpg"))
        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )
        assertTrue(filtered.phoneOnly.isEmpty())
        assertEquals(0, filtered.phoneOnly.size)
    }

    /** 忽略只影响"要不要列出来"，不影响对齐统计 —— 匹配率不能被忽略名单美化。 */
    @Test
    fun ignoreDoesNotChangeAlignedCounts() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )

        assertEquals(full.alignedCount, filtered.alignedCount)
        assertEquals(full.nasTotal, filtered.nasTotal)
        assertEquals(full.phoneTotal, filtered.phoneTotal)
    }

    @Test
    fun emptyIgnoreListChangesNothing() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val filtered = BacklogPlanner.analyze(observed, Fixtures.phoneOnly(), ignored = emptySet())

        assertEquals(full.nasOnly.size, filtered.nasOnly.size)
    }
}
