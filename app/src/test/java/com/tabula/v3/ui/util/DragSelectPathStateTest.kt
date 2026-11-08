package com.tabula.v3.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r293：拖选「回退即取消」的纯状态机测试。
 * 先按 r292「只加选」实现跑红，再改成路径栈转绿。
 */
class DragSelectPathStateTest {

    /** 走一格，返回这一格之后状态机维护的选区快照。 */
    private fun DragSelectPathState.step(id: String): Set<String> {
        apply(id)
        return selection
    }

    @Test
    fun `前进到新项会加选`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        assertEquals(setOf("a"), path.step("a"))
        assertEquals(setOf("a", "b"), path.step("b"))
    }

    @Test
    fun `原路回退撤销本轮新增的项`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        path.step("a")
        path.step("b")
        assertEquals(setOf("a", "b", "c"), path.step("c"))
        val delta = path.apply("b") // 手指回到 b：c 是本轮新增，应撤销
        assertEquals(setOf("a", "b"), path.selection)
        assertTrue(delta.removed.contains("c"))
        assertTrue(delta.added.isEmpty())
    }

    @Test
    fun `拖动前已选中的项不会被回退撤销`() {
        val path = DragSelectPathState()
        path.begin(setOf("x"))
        path.step("x") // 起点本来就选中，不算本轮新增
        path.step("b")
        path.step("c")
        path.step("x") // 回到起点：撤销 b、c，保留 x
        assertEquals(setOf("x"), path.selection)
    }

    @Test
    fun `回退之后再前进可以重新加选`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        path.step("a")
        path.step("b")
        path.step("a") // 回到 a，撤销 b
        assertEquals(setOf("a"), path.selection)
        assertEquals(setOf("a", "b"), path.step("b")) // 再前进到 b，应重新加选
    }

    @Test
    fun `回退到起点只撤销起点之后的项 不撤销起点自己`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        path.step("a")
        path.step("b")
        assertEquals(setOf("a"), path.step("a"))
        // 起点也是本轮新增的，回退到它不会把它自己撤销（路径截断到 pos+1）
        assertEquals(1, path.steps)
    }

    @Test
    fun `同一格重复事件不会重复处理`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        assertEquals(setOf("a"), path.step("a"))
        val delta = path.apply("a")
        assertFalse(delta.changed)
        assertEquals(setOf("a"), path.selection)
        assertEquals(1, path.steps)
    }

    @Test
    fun `reset 之后重新开始一轮`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        path.step("a")
        path.step("b")
        path.reset()
        assertEquals(0, path.steps)
        assertEquals(emptySet<String>(), path.selection)
        path.begin(emptySet())
        assertEquals(setOf("z"), path.step("z"))
    }

    @Test
    fun `状态机自己维护快照 连续多步不依赖外部回读`() {
        val path = DragSelectPathState()
        path.begin(emptySet())
        // 模拟同一帧里连续几个 pointer 事件，期间外部 selected 完全没更新
        path.apply("a")
        path.apply("b")
        path.apply("c")
        assertEquals(setOf("a", "b", "c"), path.selection)
        val delta = path.apply("a")
        assertEquals(setOf("a"), path.selection)
        assertEquals(setOf("b", "c"), delta.removed)
    }
}
