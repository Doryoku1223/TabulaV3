package com.liangqing.photos.deck

import com.tabula.v3.data.repository.NasDuplicatePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r663（用户：「我自己可以选择，保留一份、还是两份或者是多份」）：
 * 组内保留集模型 —— 默认留一份、可切到任意份；保留集为空 = 整组都不要（另一条确认流程）。
 */
class NasDuplicateKeepPlanTest {

    private fun group(vararg paths: String) = NasDuplicatePolicy.Group(
        members = paths.map { NasDuplicatePolicy.Entry(it, it.substringAfterLast('/'), 2L * 1024 * 1024) }.toList(),
        sizeBytes = 2L * 1024 * 1024
    )

    @Test
    fun `default keeps exactly the first path`() {
        val g = group("/a/1.jpg", "/a/2.jpg", "/a/3.jpg")
        assertEquals(setOf("/a/1.jpg"), NasDuplicateKeepPlan.defaultKeep(g))
    }

    @Test
    fun `toggle supports keeping any number of copies`() {
        var keep = NasDuplicateKeepPlan.defaultKeep(group("/a/1.jpg", "/a/2.jpg", "/a/3.jpg"))
        keep = NasDuplicateKeepPlan.toggle(keep, "/a/2.jpg")
        keep = NasDuplicateKeepPlan.toggle(keep, "/a/3.jpg")
        assertEquals(setOf("/a/1.jpg", "/a/2.jpg", "/a/3.jpg"), keep)
        keep = NasDuplicateKeepPlan.toggle(keep, "/a/1.jpg")
        assertEquals(setOf("/a/2.jpg", "/a/3.jpg"), keep)
    }

    @Test
    fun `victims are everything outside the keep set`() {
        val g = group("/a/1.jpg", "/a/2.jpg", "/a/3.jpg")
        assertEquals(
            listOf("/a/2.jpg", "/a/3.jpg"),
            NasDuplicateKeepPlan.victimsOf(g, setOf("/a/1.jpg"))
        )
        assertEquals(
            listOf("/a/3.jpg"),
            NasDuplicateKeepPlan.victimsOf(g, setOf("/a/1.jpg", "/a/2.jpg"))
        )
        // 保留集为空 = 整组都要移走（调用方负责二次确认）。
        assertEquals(3, NasDuplicateKeepPlan.victimsOf(g, emptySet()).size)
    }

    @Test
    fun `action label reflects kept and moved counts`() {
        val g = group("/a/1.jpg", "/a/2.jpg", "/a/3.jpg")
        assertEquals("保留 1 份，其余 2 份移隔离", NasDuplicateKeepPlan.actionLabel(g, setOf("/a/1.jpg")))
        assertEquals("保留 2 份，其余 1 份移隔离", NasDuplicateKeepPlan.actionLabel(g, setOf("/a/1.jpg", "/a/2.jpg")))
        assertEquals("全部保留", NasDuplicateKeepPlan.actionLabel(g, g.members.map { it.path }.toSet()))
        assertEquals("整组都不要", NasDuplicateKeepPlan.actionLabel(g, emptySet()))
    }
}